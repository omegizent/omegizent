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

package org.omegizent.qdrant;

import org.omegizent.ConsoleLogger;
import org.omegizent.TaskRunner;
import org.omegizent.TestSupport;
import org.omegizent.ThreadUtil;
import org.omegizent.TimeUtil;
import org.omegizent.embedding.EmbeddingModel;
import org.omegizent.embedding.EmbeddingVector;
import org.omegizent.embedding.ImmutableDoubleArray;

import com.google.common.util.concurrent.ListenableFuture;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.VectorsFactory;
import io.qdrant.client.grpc.Collections;
import io.qdrant.client.grpc.Common;
import io.qdrant.client.grpc.Points;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedList;
import java.util.List;

import static io.qdrant.client.PointIdFactory.id;
import static io.qdrant.client.QueryFactory.nearest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith( MockitoExtension.class )
class QdrantServiceTest
{
    private final String collectionNamePrefix = "omegizent_QdrantServiceTest_";

    @Mock private TimeUtil                                                    mockTimeUtil;
    @Mock private ThreadUtil                                                  mockThreadUtil;
    @Mock private ConsoleLogger                                               mockConsoleLogger;
    @Mock private QdrantClientFactory                                         mockQdrantClientFactory;
    @Mock private QdrantClient                                                mockQdrantClient;
    @Mock private EmbeddingModel                                              mockEmbeddingModelPrimary;
    @Mock private EmbeddingModel                                              mockEmbeddingModelSecondary;
    @Mock private ListenableFuture< Boolean >                                 mockBooleanListenableFuture;
    @Mock private ListenableFuture< Collections.CollectionOperationResponse > mockCollectionResponseListenableFuture;
    @Mock private Collections.CollectionOperationResponse                     mockCollectionOperationResponse;
    @Mock private ListenableFuture< Points.UpdateResult >                     mockUpdateResultListenableFuture;
    @Mock private ListenableFuture< List< Points.ScoredPoint >>               mockScoredPointsListenableFuture;

    @Test
    void testConstructor_nullCollectionNamePrefix()
    {
        TaskRunner taskRunner = new TaskRunner( 0, this.mockTimeUtil, this.mockThreadUtil, this.mockConsoleLogger );

        @SuppressWarnings( { "DataFlowIssue", "resource" } )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new QdrantService( null, false, taskRunner, this.mockQdrantClientFactory ));

        assertEquals( "Collection name prefix must not be null.", exception.getMessage() );
    }

    @Test
    void testConstructor_nullTaskRunner()
    {
        String testName = "testConstructor_nullTaskRunner";

        @SuppressWarnings( { "DataFlowIssue", "resource" } )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new QdrantService( testName, false, null, this.mockQdrantClientFactory ));

        assertEquals( "Task runner must not be null.", exception.getMessage() );
    }

    @Test
    void testConstructor_nullQdrantClientFactory()
    {
        String testName = "testConstructor_nullQdrantClientFactory";
        TaskRunner taskRunner = new TaskRunner( 0, this.mockTimeUtil, this.mockThreadUtil, this.mockConsoleLogger );

        @SuppressWarnings( { "DataFlowIssue", "resource" } )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new QdrantService( testName, false, taskRunner, null ));

        assertEquals( "Qdrant client factory must not be null.", exception.getMessage() );
    }

    @Test
    void testCollectionExists_returnsNull() throws Exception
    {
        long id = 1_100;
        String testName = "testCollectionExists_returnsNull";

        when( this.mockEmbeddingModelPrimary.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModelPrimary.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModelPrimary );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModelPrimary, vector );

        Collections.VectorParams vectorParams = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( this.mockEmbeddingModelPrimary.getVectorLength() )
                .build();

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( id( id ))
                .setVectors( VectorsFactory.vectors( vector.toFloatArray() ))
                .build();

        // mock initial initialization failure
        when( this.mockQdrantClient.collectionExistsAsync( this.getCollectionName() ))
                .thenReturn( this.mockBooleanListenableFuture );
        when( this.mockBooleanListenableFuture.get() ).thenReturn( null, false );

        // mock subsequent initialization success
        when( this.mockQdrantClient.createCollectionAsync( this.getCollectionName(), vectorParams ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockCollectionResponseListenableFuture.get() ).thenReturn( this.mockCollectionOperationResponse );
        when( this.mockCollectionOperationResponse.getResult() ).thenReturn( true );
        when( this.mockQdrantClient.upsertAsync( this.getCollectionName(), List.of( point )))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            RuntimeException exception =
                    assertThrowsExactly( RuntimeException.class, () -> qdrantService.upsert( embeddingVector ));

            String expectedMessage =
                    String.format( "Qdrant - Check Collection Exists - %s, Returned Null", this.getCollectionName() );
            assertEquals( expectedMessage, exception.getMessage() );

            // verify that initialization works on subsequent attempt after initial failure
            qdrantService.upsert( embeddingVector );
        }
    }

    @Test
    void testDeleteCollection_returnsNull() throws Exception
    {
        long id = 1_200;
        String testName = "testDeleteCollection_returnsNull";

        when( this.mockEmbeddingModelPrimary.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModelPrimary.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModelPrimary );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModelPrimary, vector );

        Collections.VectorParams vectorParams = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( this.mockEmbeddingModelPrimary.getVectorLength() )
                .build();

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( id( id ))
                .setVectors( VectorsFactory.vectors( vector.toFloatArray() ))
                .build();

        // mock initial initialization failure
        when( this.mockQdrantClient.collectionExistsAsync( this.getCollectionName() ))
                .thenReturn( this.mockBooleanListenableFuture );
        when( this.mockBooleanListenableFuture.get() ).thenReturn( true );
        when( this.mockQdrantClient.deleteCollectionAsync( this.getCollectionName() ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockCollectionResponseListenableFuture.get() )
                .thenReturn( null, this.mockCollectionOperationResponse );
        when( this.mockCollectionOperationResponse.getResult() ).thenReturn( true );

        // mock subsequent initialization success
        when( this.mockQdrantClient.createCollectionAsync( this.getCollectionName(), vectorParams ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockQdrantClient.upsertAsync( this.getCollectionName(), List.of( point )))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            RuntimeException exception =
                    assertThrowsExactly( RuntimeException.class, () -> qdrantService.upsert( embeddingVector ));

            String expectedMessage =
                    String.format( "Qdrant - Delete Collection - %s, Returned Null", this.getCollectionName() );
            assertEquals( expectedMessage, exception.getMessage() );

            // verify that initialization works on subsequent attempt after initial failure
            qdrantService.upsert( embeddingVector );
        }
    }

    @Test
    void testDeleteCollection_returnsFalse() throws Exception
    {
        long id = 1_300;
        String testName = "testDeleteCollection_returnsFalse";

        when( this.mockEmbeddingModelPrimary.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModelPrimary.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModelPrimary );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModelPrimary, vector );

        Collections.VectorParams vectorParams = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( this.mockEmbeddingModelPrimary.getVectorLength() )
                .build();

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( id( id ))
                .setVectors( VectorsFactory.vectors( vector.toFloatArray() ))
                .build();

        // mock initial initialization failure
        when( this.mockQdrantClient.collectionExistsAsync( this.getCollectionName() ))
                .thenReturn( this.mockBooleanListenableFuture );
        when( this.mockBooleanListenableFuture.get() ).thenReturn( true );
        when( this.mockQdrantClient.deleteCollectionAsync( this.getCollectionName() ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockCollectionResponseListenableFuture.get() ).thenReturn( this.mockCollectionOperationResponse );
        when( this.mockCollectionOperationResponse.getResult() ).thenReturn( false, true );

        // mock subsequent initialization success
        when( this.mockQdrantClient.createCollectionAsync( this.getCollectionName(), vectorParams ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockQdrantClient.upsertAsync( this.getCollectionName(), List.of( point )))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            RuntimeException exception =
                    assertThrowsExactly( RuntimeException.class, () -> qdrantService.upsert( embeddingVector ));

            String expectedMessage =
                    String.format( "Qdrant - Delete Collection - %s, Failed", this.getCollectionName() );
            assertEquals( expectedMessage, exception.getMessage() );

            // verify that initialization works on subsequent attempt after initial failure
            qdrantService.upsert( embeddingVector );
        }
    }

    @Test
    void testCreateCollection_returnsNull() throws Exception
    {
        long id = 1_400;
        String testName = "testCreateCollection_returnsNull";

        when( this.mockEmbeddingModelPrimary.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModelPrimary.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModelPrimary );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModelPrimary, vector );

        Collections.VectorParams vectorParams = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( this.mockEmbeddingModelPrimary.getVectorLength() )
                .build();

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( id( id ))
                .setVectors( VectorsFactory.vectors( vector.toFloatArray() ))
                .build();

        // mock initial initialization failure
        when( this.mockQdrantClient.collectionExistsAsync( this.getCollectionName() ))
                .thenReturn( this.mockBooleanListenableFuture );
        when( this.mockBooleanListenableFuture.get() ).thenReturn( true, false );
        when( this.mockQdrantClient.deleteCollectionAsync( this.getCollectionName() ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockCollectionResponseListenableFuture.get() )
                .thenReturn( this.mockCollectionOperationResponse, null, this.mockCollectionOperationResponse );
        when( this.mockCollectionOperationResponse.getResult() ).thenReturn( true );
        when( this.mockQdrantClient.createCollectionAsync( this.getCollectionName(), vectorParams ))
                .thenReturn( this.mockCollectionResponseListenableFuture );

        // mock subsequent initialization success
        when( this.mockQdrantClient.upsertAsync( this.getCollectionName(), List.of( point )))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            RuntimeException exception =
                    assertThrowsExactly( RuntimeException.class, () -> qdrantService.upsert( embeddingVector ));

            String expectedMessage =
                    String.format( "Qdrant - Create Collection - %s, Returned Null", this.getCollectionName() );
            assertEquals( expectedMessage, exception.getMessage() );

            // verify that initialization works on subsequent attempt after initial failure
            qdrantService.upsert( embeddingVector );
            verify( this.mockQdrantClient, times( 2 )).createCollectionAsync( this.getCollectionName(), vectorParams );
        }
    }

    @Test
    void testCreateCollection_returnsFalse() throws Exception
    {
        long id = 1_500;
        String testName = "testCreateCollection_returnsFalse";

        when( this.mockEmbeddingModelPrimary.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModelPrimary.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModelPrimary );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModelPrimary, vector );

        Collections.VectorParams vectorParams = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( this.mockEmbeddingModelPrimary.getVectorLength() )
                .build();

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( id( id ))
                .setVectors( VectorsFactory.vectors( vector.toFloatArray() ))
                .build();

        // mock initial initialization failure
        when( this.mockQdrantClient.collectionExistsAsync( this.getCollectionName() ))
                .thenReturn( this.mockBooleanListenableFuture );
        when( this.mockBooleanListenableFuture.get() ).thenReturn( true, false );
        when( this.mockQdrantClient.deleteCollectionAsync( this.getCollectionName() ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockCollectionResponseListenableFuture.get() ).thenReturn( this.mockCollectionOperationResponse );
        when( this.mockCollectionOperationResponse.getResult() ).thenReturn( true, false, true );
        when( this.mockQdrantClient.createCollectionAsync( this.getCollectionName(), vectorParams ))
                .thenReturn( this.mockCollectionResponseListenableFuture );

        // mock subsequent initialization success
        when( this.mockQdrantClient.upsertAsync( this.getCollectionName(), List.of( point )))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            RuntimeException exception =
                    assertThrowsExactly( RuntimeException.class, () -> qdrantService.upsert( embeddingVector ));

            String expectedMessage =
                    String.format( "Qdrant - Create Collection - %s, Failed", this.getCollectionName() );
            assertEquals( expectedMessage, exception.getMessage() );

            // verify that initialization works on subsequent attempt after initial failure
            qdrantService.upsert( embeddingVector );
            verify( this.mockQdrantClient, times( 2 )).createCollectionAsync( this.getCollectionName(), vectorParams );
        }
    }

    @Test
    void testInitializeCollection_oncePerModel() throws Exception
    {
        long idPrimary = 1_600;
        long idSecondary = 1_700;

        String testNamePrimary = "testInitializeCollection_oncePerModel_primary";
        String testNameSecondary = "testInitializeCollection_oncePerModel_secondary";

        String collectionNamePrimary = this.collectionNamePrefix + testNamePrimary;
        String collectionNameSecondary = this.collectionNamePrefix + testNameSecondary;

        when( this.mockEmbeddingModelPrimary.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModelSecondary.getVectorLength() ).thenReturn( 20 );

        when( this.mockEmbeddingModelPrimary.getName() ).thenReturn( testNamePrimary );
        when( this.mockEmbeddingModelSecondary.getName() ).thenReturn( testNameSecondary );

        when( this.mockQdrantClient.collectionExistsAsync( collectionNamePrimary ))
                .thenReturn( this.mockBooleanListenableFuture );
        when( this.mockQdrantClient.collectionExistsAsync( collectionNameSecondary ))
                .thenReturn( this.mockBooleanListenableFuture );

        Collections.VectorParams vectorParamsPrimary = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( this.mockEmbeddingModelPrimary.getVectorLength() )
                .build();
        Collections.VectorParams vectorParamsSecondary = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( this.mockEmbeddingModelSecondary.getVectorLength() )
                .build();

        when( this.mockQdrantClient.createCollectionAsync( collectionNamePrimary, vectorParamsPrimary ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockQdrantClient.createCollectionAsync( collectionNameSecondary, vectorParamsSecondary ))
                .thenReturn( this.mockCollectionResponseListenableFuture );

        when( this.mockBooleanListenableFuture.get() ).thenReturn( false );
        when( this.mockCollectionResponseListenableFuture.get() ).thenReturn( this.mockCollectionOperationResponse );
        when( this.mockCollectionOperationResponse.getResult() ).thenReturn( true );

        ImmutableDoubleArray vectorPrimary = TestSupport.getVector( idPrimary, this.mockEmbeddingModelPrimary );
        ImmutableDoubleArray vectorSecondary = TestSupport.getVector( idSecondary, this.mockEmbeddingModelSecondary );

        EmbeddingVector embeddingVectorPrimary =
                new EmbeddingVector( idPrimary, this.mockEmbeddingModelPrimary, vectorPrimary );
        EmbeddingVector embeddingVectorSecondary =
                new EmbeddingVector( idSecondary, this.mockEmbeddingModelSecondary, vectorSecondary );

        Points.PointStruct pointPrimary = Points.PointStruct.newBuilder()
                .setId( id( idPrimary ))
                .setVectors( VectorsFactory.vectors( vectorPrimary.toFloatArray() ))
                .build();
        Points.PointStruct pointSecondary = Points.PointStruct.newBuilder()
                .setId( id( idSecondary ))
                .setVectors( VectorsFactory.vectors( vectorSecondary.toFloatArray() ))
                .build();

        Points.QueryPoints queryPrimary = Points.QueryPoints.newBuilder()
                .setCollectionName( collectionNamePrimary )
                .setQuery( nearest( vectorPrimary.toFloatArray() ))
                .build();
        Points.QueryPoints querySecondary = Points.QueryPoints.newBuilder()
                .setCollectionName( collectionNameSecondary )
                .setQuery( nearest( vectorSecondary.toFloatArray() ))
                .build();

        when( this.mockQdrantClient.upsertAsync( collectionNamePrimary, List.of( pointPrimary )))
                .thenReturn( this.mockUpdateResultListenableFuture );
        when( this.mockQdrantClient.upsertAsync( collectionNameSecondary, List.of( pointSecondary )))
                .thenReturn( this.mockUpdateResultListenableFuture );

        when( this.mockQdrantClient.queryAsync( queryPrimary )).thenReturn( this.mockScoredPointsListenableFuture );
        when( this.mockQdrantClient.queryAsync( querySecondary )).thenReturn( this.mockScoredPointsListenableFuture );

        when( this.mockScoredPointsListenableFuture.get() ).thenReturn( List.of() );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            qdrantService.upsert( embeddingVectorPrimary );
            qdrantService.upsert( embeddingVectorPrimary );
            qdrantService.search( embeddingVectorSecondary );
            qdrantService.upsert( embeddingVectorSecondary );
            qdrantService.search( embeddingVectorPrimary );
            qdrantService.search( embeddingVectorSecondary );

            // verify that collection initialization occurs only once per embedding model
            verify( this.mockQdrantClient ).collectionExistsAsync( collectionNamePrimary );
            verify( this.mockQdrantClient ).collectionExistsAsync( collectionNameSecondary );
        }
    }

    @Test
    void testUpsert_nullEmbeddingVector()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class, () -> qdrantService.upsert( null ));

            assertEquals( "Embedding vector must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testUpsert_success() throws Exception
    {
        long id = 1_800;
        String testName = "testUpsert_success";

        when( this.mockEmbeddingModelPrimary.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModelPrimary.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModelPrimary );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModelPrimary, vector );

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( id( id ))
                .setVectors( VectorsFactory.vectors( vector.toFloatArray() ))
                .build();

        this.mockInitializeCollection();

        when( this.mockQdrantClient.upsertAsync( this.getCollectionName(), List.of( point )))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( true ))
        {
            qdrantService.upsert( embeddingVector );
            clearInvocations( this.mockConsoleLogger );
            qdrantService.upsert( embeddingVector );
        }

        InOrder inOrder = inOrder( this.mockConsoleLogger );

        String prefix = String.format( "Qdrant - Upsert Point - %s, ", this.getCollectionName() );

        inOrder.verify( this.mockConsoleLogger ).println( prefix + "Starting, Point ID: 1,800" );
        inOrder.verify( this.mockConsoleLogger ).println( prefix + "Complete, Duration: 0 ms" );

        inOrder.verifyNoMoreInteractions();
        verifyNoMoreInteractions( this.mockConsoleLogger );
    }

    @Test
    void testSearch_nullEmbeddingVector()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class, () -> qdrantService.search( null ));

            assertEquals( "Embedding vector must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testSearch_success() throws Exception
    {
        long id = 1_900;
        String testName = "testSearch_success";

        when( this.mockEmbeddingModelPrimary.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModelPrimary.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModelPrimary );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModelPrimary, vector );

        long resultId1 = 42;
        long resultId2 = 13;
        long resultId3 = 74;

        float resultScore1 = 0.6f;
        float resultScore2 = 0.5f;
        float resultScore3 = 0.4f;

        List< SearchResult > expectedResults = new LinkedList<>();
        expectedResults.add( new SearchResult( resultId1, resultScore1 ));
        expectedResults.add( new SearchResult( resultId2, resultScore2 ));
        expectedResults.add( new SearchResult( resultId3, resultScore3 ));

        Points.QueryPoints query = Points.QueryPoints.newBuilder()
                .setCollectionName( this.getCollectionName() )
                .setQuery( nearest( vector.toFloatArray() ))
                .build();

        List< Points.ScoredPoint > scoredPoints = new LinkedList<>();
        scoredPoints.add( this.mockScoredPoint( resultId1, resultScore1 ));
        scoredPoints.add( this.mockScoredPoint( resultId2, resultScore2 ));
        scoredPoints.add( this.mockScoredPoint( resultId3, resultScore3 ));

        this.mockInitializeCollection();

        when( this.mockQdrantClient.queryAsync( query )).thenReturn( this.mockScoredPointsListenableFuture );
        when( this.mockScoredPointsListenableFuture.get() ).thenReturn( scoredPoints );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            List< SearchResult > actualResults = qdrantService.search( embeddingVector );
            assertThat( actualResults ).as( "Search Results" ).containsExactlyElementsOf( expectedResults );
        }
    }

    private String getCollectionName()
    {
        return this.collectionNamePrefix + this.mockEmbeddingModelPrimary.getName();
    }

    private void mockInitializeCollection() throws Exception
    {
        Collections.VectorParams vectorParams = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( this.mockEmbeddingModelPrimary.getVectorLength() )
                .build();

        when( this.mockQdrantClient.collectionExistsAsync( this.getCollectionName() ))
                .thenReturn( this.mockBooleanListenableFuture );
        when( this.mockBooleanListenableFuture.get() ).thenReturn( false );
        when( this.mockQdrantClient.createCollectionAsync( this.getCollectionName(), vectorParams ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockCollectionResponseListenableFuture.get() ).thenReturn( this.mockCollectionOperationResponse );
        when( this.mockCollectionOperationResponse.getResult() ).thenReturn( true );
    }

    private QdrantService createQdrantService( boolean logSummary )
    {
        when( this.mockQdrantClientFactory.create() ).thenReturn( this.mockQdrantClient );
        TaskRunner taskRunner = new TaskRunner( 0, this.mockTimeUtil, this.mockThreadUtil, this.mockConsoleLogger );
        return new QdrantService( this.collectionNamePrefix, logSummary, taskRunner, this.mockQdrantClientFactory );
    }

    private Points.ScoredPoint mockScoredPoint( long id, float score )
    {
        Points.ScoredPoint scoredPoint = Mockito.mock( Points.ScoredPoint.class );
        Common.PointId pointId = Mockito.mock( Common.PointId.class );
        when( scoredPoint.getId() ).thenReturn( pointId );
        when( pointId.getNum() ).thenReturn( id );
        when ( scoredPoint.getScore() ).thenReturn( score );
        return scoredPoint;
    }
}
