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

package org.omegizent.ingest.markdown;

import org.omegizent.DocumentLocator;
import org.omegizent.TestSupport;
import org.omegizent.embedding.EmbeddingModel;
import org.omegizent.embedding.EmbeddingService;
import org.omegizent.embedding.EmbeddingVector;
import org.omegizent.embedding.ImmutableDoubleArray;
import org.omegizent.qdrant.QdrantService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith( MockitoExtension.class )
class MarkdownLoaderTest
{
    @Mock private MarkdownSplitter mockMarkdownSplitter;
    @Mock private EmbeddingService mockEmbeddingService;
    @Mock private QdrantService    mockQdrantService;
    @Mock private EmbeddingModel   mockEmbeddingModel;

    @Test
    void testConstructor_nullEmbeddingService()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly( IllegalArgumentException.class, () ->
                new MarkdownLoader( this.mockMarkdownSplitter, null, this.mockQdrantService ));

        assertEquals( "Embedding service must not be null.", exception.getMessage() );
    }

    @Test
    void testConstructor_nullQdrantService()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly( IllegalArgumentException.class, () ->
                new MarkdownLoader( this.mockMarkdownSplitter, this.mockEmbeddingService, null ));

        assertEquals( "Qdrant service must not be null.", exception.getMessage() );
    }

    @Test
    void testLoad_nullPath()
    {
        MarkdownLoader markdownLoader =
                new MarkdownLoader( this.mockMarkdownSplitter, this.mockEmbeddingService, this.mockQdrantService );

        IllegalArgumentException exception = assertThrowsExactly( IllegalArgumentException.class, () ->
                markdownLoader.load( null ));

        assertEquals( "Path must not be null.", exception.getMessage() );
    }


    @Test
    void testLoad_success()
    {
        Path testPath = Paths.get( "test.md" );

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        List< String > testChunks = new LinkedList<>();
        testChunks.add( "Chunk 1" );
        testChunks.add( "Chunk 2" );
        testChunks.add( "Chunk 3" );

        ImmutableDoubleArray testVector1 = TestSupport.getVector( 3_100, this.mockEmbeddingModel );
        ImmutableDoubleArray testVector2 = TestSupport.getVector( 3_200, this.mockEmbeddingModel );
        ImmutableDoubleArray testVector3 = TestSupport.getVector( 3_300, this.mockEmbeddingModel );

        EmbeddingVector testEmbeddingVector1 = new EmbeddingVector( 3_100, this.mockEmbeddingModel, testVector1 );
        EmbeddingVector testEmbeddingVector2 = new EmbeddingVector( 3_200, this.mockEmbeddingModel, testVector2 );
        EmbeddingVector testEmbeddingVector3 = new EmbeddingVector( 3_300, this.mockEmbeddingModel, testVector3 );

        MarkdownLoader markdownLoader = new MarkdownLoader(
                this.mockMarkdownSplitter, this.mockEmbeddingService, this.mockQdrantService );

        when( this.mockMarkdownSplitter.split( testPath )).thenReturn( testChunks );
        when( this.mockEmbeddingService.getEmbedding( testChunks.get( 0 ))).thenReturn( testEmbeddingVector1 );
        when( this.mockEmbeddingService.getEmbedding( testChunks.get( 1 ))).thenReturn( testEmbeddingVector2 );
        when( this.mockEmbeddingService.getEmbedding( testChunks.get( 2 ))).thenReturn( testEmbeddingVector3 );

        markdownLoader.load( testPath );

        List< String > documentLocatorList = List.of( DocumentLocator.README );
        verify( this.mockQdrantService ).upsert( testEmbeddingVector1, documentLocatorList );
        verify( this.mockQdrantService ).upsert( testEmbeddingVector2, documentLocatorList );
        verify( this.mockQdrantService ).upsert( testEmbeddingVector3, documentLocatorList );
    }
}
