/*

Copyright 2025-2026 Jeffrey J. Weston <jjweston@gmail.com>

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

package org.omegizent.embedding;

import org.omegizent.TestSupport;
import org.omegizent.openai.EmbeddingApiService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.when;

@ExtendWith( MockitoExtension.class )
class EmbeddingServiceTest
{
    @Mock private EmbeddingCacheService mockEmbeddingCacheService;
    @Mock private EmbeddingApiService   mockEmbeddingApiService;
    @Mock private EmbeddingModel        mockEmbeddingModel;

    @Test
    void testConstructor_nullEmbeddingModel()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new EmbeddingService( null, this.mockEmbeddingCacheService, this.mockEmbeddingApiService ));

        assertEquals( "Embedding model must not be null.", exception.getMessage() );
    }

    @Test
    void testConstructor_nullEmbeddingCacheService()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new EmbeddingService( this.mockEmbeddingModel, null, this.mockEmbeddingApiService ));

        assertEquals( "Embedding cache service must not be null.", exception.getMessage() );
    }

    @Test
    void testConstructor_nullEmbeddingApiService()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new EmbeddingService( this.mockEmbeddingModel, this.mockEmbeddingCacheService, null ));

        assertEquals( "Embedding API service must not be null.", exception.getMessage() );
    }

    @Test
    void testGetEmbedding_cacheHit_defaultEmbeddingModel()
    {
        String input = "testGetEmbedding_cacheHit_defaultEmbeddingModel";
        EmbeddingModel defaultEmbeddingModel = EmbeddingModel.TEXT_EMBEDDING_3_LARGE;

        ImmutableDoubleArray vector = TestSupport.getVector( 4_100, defaultEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( 4_100, defaultEmbeddingModel, vector );

        EmbeddingService embeddingService =
                new EmbeddingService( this.mockEmbeddingCacheService, this.mockEmbeddingApiService );

        when( this.mockEmbeddingCacheService.getEmbedding( defaultEmbeddingModel, input ))
                .thenReturn( embeddingVector );

        EmbeddingVector actualEmbeddingVector = embeddingService.getEmbedding( input );
        assertEquals( embeddingVector, actualEmbeddingVector );
    }

    @Test
    void testGetEmbedding_cacheMiss()
    {
        String input = "testGetEmbedding_cacheMiss";

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray vector = TestSupport.getVector( 4_200, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( 4_200, this.mockEmbeddingModel, vector );

        EmbeddingService embeddingService = new EmbeddingService(
                this.mockEmbeddingModel, this.mockEmbeddingCacheService, this.mockEmbeddingApiService );

        when( this.mockEmbeddingCacheService.getEmbedding( this.mockEmbeddingModel, input ))
                .thenReturn( null );

        when( this.mockEmbeddingApiService.getEmbeddingVector( this.mockEmbeddingModel, input )).thenReturn( vector );

        when( this.mockEmbeddingCacheService.cacheEmbedding( this.mockEmbeddingModel, input, vector ))
                .thenReturn( embeddingVector );

        EmbeddingVector actualEmbeddingVector = embeddingService.getEmbedding( input );
        assertEquals( embeddingVector, actualEmbeddingVector );
    }
}
