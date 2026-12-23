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

package org.omegizent.qdrant;

import org.omegizent.embedding.EmbeddingModel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith( MockitoExtension.class )
public class QdrantInitializerTest
{
    private final long schemaVersion = 2L;

    @Mock private EmbeddingModel mockEmbeddingModel;
    @Mock private QdrantService  mockQdrantService;

    @Test
    void testConstructor_nullEmbeddingModel()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new QdrantInitializer( null, this.mockQdrantService ));

        assertEquals( "Embedding model must not be null.", exception.getMessage() );
    }

    @Test
    void testConstructor_nullQdrantService()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new QdrantInitializer( this.mockEmbeddingModel, null ));

        assertEquals( "Qdrant service must not be null.", exception.getMessage() );
    }

    @Test
    void testInitialize_missingCollection()
    {
        when( this.mockQdrantService.collectionExists( this.mockEmbeddingModel )).thenReturn( false );

        QdrantInitializer qdrantInitializer = new QdrantInitializer( this.mockEmbeddingModel, this.mockQdrantService );
        qdrantInitializer.initialize();

        InOrder inOrder = inOrder( this.mockQdrantService );
        inOrder.verify( this.mockQdrantService ).collectionExists( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).createCollection( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).createPayloadIndex( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).setSchemaVersion( this.mockEmbeddingModel, this.schemaVersion );
        inOrder.verifyNoMoreInteractions();
        verifyNoMoreInteractions( this.mockQdrantService );
    }

    @ParameterizedTest
    @NullSource
    @ValueSource( longs = 1L )
    void testInitialize_missingOrOldSchemaVersion( Long schemaVersion )
    {
        when( this.mockQdrantService.collectionExists( this.mockEmbeddingModel )).thenReturn( true );
        when( this.mockQdrantService.getSchemaVersion( this.mockEmbeddingModel )).thenReturn( schemaVersion );

        QdrantInitializer qdrantInitializer = new QdrantInitializer( this.mockEmbeddingModel, this.mockQdrantService );
        qdrantInitializer.initialize();

        InOrder inOrder = inOrder( this.mockQdrantService );
        inOrder.verify( this.mockQdrantService ).collectionExists( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).getSchemaVersion( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).deleteCollection( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).createCollection( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).createPayloadIndex( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).setSchemaVersion( this.mockEmbeddingModel, this.schemaVersion );
        inOrder.verifyNoMoreInteractions();
        verifyNoMoreInteractions( this.mockQdrantService );
    }

    @Test
    void testInitialize_unsupportedSchemaVersion()
    {
        when( this.mockQdrantService.collectionExists( this.mockEmbeddingModel )).thenReturn( true );
        when( this.mockQdrantService.getSchemaVersion( this.mockEmbeddingModel )).thenReturn( 8_192L );

        QdrantInitializer qdrantInitializer = new QdrantInitializer( this.mockEmbeddingModel, this.mockQdrantService );

        IllegalStateException exception =
                assertThrowsExactly( IllegalStateException.class, qdrantInitializer::initialize );

        assertEquals( "Unsupported Schema Version: 8192", exception.getMessage() );

        InOrder inOrder = inOrder( this.mockQdrantService );
        inOrder.verify( this.mockQdrantService ).collectionExists( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).getSchemaVersion( this.mockEmbeddingModel );
        inOrder.verifyNoMoreInteractions();
        verifyNoMoreInteractions( this.mockQdrantService );
    }

    @Test
    void testInitialize_currentSchemaVersion()
    {
        when( this.mockQdrantService.collectionExists( this.mockEmbeddingModel )).thenReturn( true );
        when( this.mockQdrantService.getSchemaVersion( this.mockEmbeddingModel )).thenReturn( this.schemaVersion );

        QdrantInitializer qdrantInitializer = new QdrantInitializer( this.mockEmbeddingModel, this.mockQdrantService );
        qdrantInitializer.initialize();

        InOrder inOrder = inOrder( this.mockQdrantService );
        inOrder.verify( this.mockQdrantService ).collectionExists( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).getSchemaVersion( this.mockEmbeddingModel );
        inOrder.verify( this.mockQdrantService ).clearCollection( this.mockEmbeddingModel );
        inOrder.verifyNoMoreInteractions();
        verifyNoMoreInteractions( this.mockQdrantService );
    }
}
