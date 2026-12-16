/*

Copyright 2026 Jeffrey J. Weston <jjweston@gmail.com>

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.

*/

package org.omegizent;

import org.omegizent.embedding.EmbeddingCacheService;
import org.omegizent.embedding.EmbeddingService;
import org.omegizent.ingest.markdown.MarkdownLoader;
import org.omegizent.openai.OpenAiApiCaller;
import org.omegizent.openai.ResponseApiService;
import org.omegizent.qdrant.QdrantInitializer;
import org.omegizent.qdrant.QdrantService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith( MockitoExtension.class )
public class ApplicationContextTest
{
    @Mock private QdrantInitializer     mockQdrantInitializer;
    @Mock private MarkdownLoader        mockMarkdownLoader;
    @Mock private EmbeddingService      mockEmbeddingService;
    @Mock private EmbeddingCacheService mockEmbeddingCacheService;
    @Mock private QdrantService         mockQdrantService;
    @Mock private OpenAiApiCaller       mockOpenAiApiCaller;
    @Mock private Connection            mockConnection;

    @Test
    void testClose_singleException() throws Exception
    {
        IllegalStateException qdrantServiceException = new IllegalStateException( "Qdrant Service Exception" );
        doThrow( qdrantServiceException ).when( this.mockQdrantService ).close();

        ApplicationContext applicationContext = this.getApplicationContext();

        RuntimeException exception = assertThrowsExactly( RuntimeException.class, applicationContext::close );
        assertEquals( "Exception while closing application context.", exception.getMessage() );
        assertNull( exception.getCause() );
        assertThat( exception.getSuppressed() )
                .as( "Suppressed Exceptions" )
                .containsExactlyInAnyOrder( qdrantServiceException );

        // verify that additional call to `close()` does not throw an exception
        applicationContext.close();

        // verify that `close()` attempted to close both resources only once
        verify( this.mockQdrantService ).close();
        verify( this.mockConnection    ).close();
    }

    @Test
    void testClose_multipleExceptions() throws Exception
    {
        SQLException connectionException = new SQLException( "Connection Exception" );
        doThrow( connectionException ).when( this.mockConnection ).close();

        IllegalStateException qdrantServiceException = new IllegalStateException( "Qdrant Service Exception" );
        doThrow( qdrantServiceException ).when( this.mockQdrantService ).close();

        ApplicationContext applicationContext = this.getApplicationContext();

        RuntimeException exception = assertThrowsExactly( RuntimeException.class, applicationContext::close );
        assertEquals( "Exception while closing application context.", exception.getMessage() );
        assertNull( exception.getCause() );
        assertThat( exception.getSuppressed() )
                .as( "Suppressed Exceptions" )
                .containsExactlyInAnyOrder( qdrantServiceException, connectionException );

        // verify that additional call to `close()` does not throw an exception
        applicationContext.close();

        // verify that `close()` attempted to close both resources only once
        verify( this.mockQdrantService ).close();
        verify( this.mockConnection    ).close();
    }

    @Test
    void testClose_noResources()
    {
        // close application context when no resources are initialized; verify no exception is thrown
        ApplicationContext applicationContext = new ApplicationContext();
        applicationContext.close();
    }

    @Test
    void testClose_qdrantServiceOnly()
    {
        // close application context twice when only qdrant service is initialized; verify qdrant service is closed once
        this.mockConnection = null;
        ApplicationContext applicationContext = this.getApplicationContext();
        applicationContext.close();
        applicationContext.close();
        verify( this.mockQdrantService ).close();
    }

    @Test
    void testClose_connectionOnly() throws Exception
    {
        // close application context twice when only connection is initialized; verify connection is closed once
        this.mockQdrantService = null;
        ApplicationContext applicationContext = this.getApplicationContext();
        applicationContext.close();
        applicationContext.close();
        verify( this.mockConnection ).close();
    }

    @Test
    void testClose_success() throws Exception
    {
        // close application context twice when both resources are initialized; verify both resources are closed once
        ApplicationContext applicationContext = this.getApplicationContext();
        applicationContext.close();
        applicationContext.close();
        verify( this.mockQdrantService ).close();
        verify( this.mockConnection    ).close();
    }

    @Test
    void testGetResponseApiService_closed()
    {
        ApplicationContext applicationContext = this.getApplicationContext();
        applicationContext.close();
        IllegalStateException exception =
                assertThrowsExactly( IllegalStateException.class, applicationContext::getResponseApiService );
        assertEquals( "Application context is closed.", exception.getMessage() );
    }

    @Test
    void testGetResponseApiService_exceptions_success()
    {
        Path readmePath = Paths.get( "readme.md" );

        IllegalArgumentException expectedQdrantInitializerException =
                new IllegalArgumentException( "Qdrant Initializer Exception" );
        doThrow( expectedQdrantInitializerException ).doNothing().when( this.mockQdrantInitializer ).initialize();

        IllegalArgumentException expectedMarkdownLoaderException =
                new IllegalArgumentException( "Markdown Loader Exception" );
        doThrow( expectedMarkdownLoaderException ).doNothing().when( this.mockMarkdownLoader ).load( readmePath );

        List< List< ? >> expectedArguments =
                List.of(
                        List.of(
                                this.mockEmbeddingService,
                                this.mockEmbeddingCacheService,
                                this.mockQdrantService,
                                this.mockOpenAiApiCaller ));

        List< List< ? >> actualArguments = new LinkedList<>();

        try ( MockedConstruction< ResponseApiService > mocked = mockConstruction(
                ResponseApiService.class, ( _, context ) -> actualArguments.add( context.arguments() )))
        {
            ApplicationContext applicationContext = this.getApplicationContext();

            // verify that an exception from QdrantInitializer is propagated
            IllegalArgumentException actualQdrantInitializerException = assertThrowsExactly(
                    IllegalArgumentException.class, applicationContext::getResponseApiService );
            assertSame( expectedQdrantInitializerException, actualQdrantInitializerException );

            // verify that an exception from MarkdownLoader is propagated
            IllegalArgumentException actualMarkdownLoaderException = assertThrowsExactly(
                    IllegalArgumentException.class, applicationContext::getResponseApiService );
            assertSame( expectedMarkdownLoaderException, actualMarkdownLoaderException );

            // verify that ResponseApiService is not constructed yet
            assertThat( actualArguments ).isEmpty();

            // verify that a third attempt works
            ResponseApiService actualResponseApiService = applicationContext.getResponseApiService();
            assertSame( actualResponseApiService, applicationContext.getResponseApiService() );
            assertEquals( expectedArguments, actualArguments );
            assertSame( mocked.constructed().getFirst(), actualResponseApiService );
            verify( this.mockQdrantInitializer, times( 3 )).initialize();
            verify( this.mockMarkdownLoader, times( 2 )).load( readmePath );

            // verify that a previously constructed ResponseApiService is not returned after closing ApplicationContext
            applicationContext.close();
            IllegalStateException exception =
                    assertThrowsExactly( IllegalStateException.class, applicationContext::getResponseApiService );
            assertEquals( "Application context is closed.", exception.getMessage() );
        }
    }

    private ApplicationContext getApplicationContext()
    {
        return new ApplicationContext(
                this.mockQdrantInitializer,
                this.mockMarkdownLoader,
                this.mockEmbeddingService,
                this.mockEmbeddingCacheService,
                this.mockQdrantService,
                this.mockOpenAiApiCaller,
                this.mockConnection );
    }
}
