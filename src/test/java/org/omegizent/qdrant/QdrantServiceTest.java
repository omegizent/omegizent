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
import io.qdrant.client.ConditionFactory;
import io.qdrant.client.PointIdFactory;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.QueryFactory;
import io.qdrant.client.ValueFactory;
import io.qdrant.client.VectorsFactory;
import io.qdrant.client.grpc.Collections;
import io.qdrant.client.grpc.Common;
import io.qdrant.client.grpc.JsonWithInt;
import io.qdrant.client.grpc.Points;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
    @Mock private EmbeddingModel                                              mockEmbeddingModel;
    @Mock private ListenableFuture< Points.UpdateResult >                     mockUpdateResultListenableFuture;
    @Mock private ListenableFuture< List< Points.ScoredPoint >>               mockScoredPointsListenableFuture;
    @Mock private ListenableFuture< Boolean >                                 mockBooleanListenableFuture;
    @Mock private ListenableFuture< Collections.CollectionOperationResponse > mockCollectionResponseListenableFuture;
    @Mock private ListenableFuture< Collections.CollectionInfo >              mockCollectionInfoListenableFuture;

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
    void testUpsert_nullEmbeddingVector()
    {
        String testName = "testUpsert_nullEmbeddingVector";
        List< String > documentLocatorList = List.of( testName );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.upsert( null, documentLocatorList ));

            assertEquals( "Embedding vector must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testUpsert_nullDocumentLocatorList()
    {
        long id = 1_100;

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModel, vector );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.upsert( embeddingVector, null ));

            assertEquals( "Document locator list must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testUpsert_emptyDocumentLocatorList()
    {
        long id = 1_200;
        List< String > documentLocatorList = List.of();

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModel, vector );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.upsert( embeddingVector, documentLocatorList ));

            assertEquals( "Document locator list must not be empty.", exception.getMessage() );
        }
    }

    @Test
    void testUpsert_documentLocatorList_nullDocumentLocator()
    {
        long id = 1_300;
        String testName = "testUpsert_documentLocatorList_nullDocumentLocator";
        List< String > documentLocatorList = new LinkedList<>();
        documentLocatorList.add( testName + "_1" );
        documentLocatorList.add( null );
        documentLocatorList.add( testName + "_3" );

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModel, vector );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.upsert( embeddingVector, documentLocatorList ));

            assertEquals( "Document locator list must not contain a null document locator.", exception.getMessage() );
        }
    }

    @Test
    void testUpsert_documentLocatorList_emptyDocumentLocator()
    {
        long id = 1_400;
        String testName = "testUpsert_documentLocatorList_emptyDocumentLocator";
        List< String > documentLocatorList = new LinkedList<>();
        documentLocatorList.add( testName + "_1" );
        documentLocatorList.add( "" );
        documentLocatorList.add( testName + "_3" );

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModel, vector );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.upsert( embeddingVector, documentLocatorList ));

            assertEquals( "Document locator list must not contain an empty document locator.", exception.getMessage() );
        }
    }

    @Test
    void testUpsert_success()
    {
        long id = 1_500;
        String testName = "testUpsert_success";
        List< String > documentLocatorList = List.of( testName );

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModel, vector );

        JsonWithInt.Value documentLocators =
                ValueFactory.list( documentLocatorList.stream().map( ValueFactory::value ).toList() );

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( PointIdFactory.id( id ))
                .setVectors( VectorsFactory.vectors( vector.toFloatArray() ))
                .putAllPayload( Map.of( "document_locators", documentLocators ))
                .build();

        when( this.mockQdrantClient.upsertAsync( this.getCollectionName(), List.of( point )))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( true ))
        {
            qdrantService.upsert( embeddingVector, documentLocatorList );
        }

        InOrder inOrder = inOrder( this.mockConsoleLogger );

        String prefix = String.format( "QdrantService - Upsert - %s, ", this.getCollectionName() );

        inOrder.verify( this.mockConsoleLogger ).println( prefix + "Starting, Point ID: 1,500" );
        inOrder.verify( this.mockConsoleLogger ).println( prefix + "Complete, Duration: 0 ms" );

        inOrder.verifyNoMoreInteractions();
        verifyNoMoreInteractions( this.mockConsoleLogger );
    }

    @Test
    void testSearch_nullEmbeddingVector()
    {
        String testName = "testSearch_nullEmbeddingVector";

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.search( null, testName ));

            assertEquals( "Embedding vector must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testSearch_nullDocumentLocator()
    {
        long id = 1_600;

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModel, vector );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.search( embeddingVector, null ));

            assertEquals( "Document locator must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testSearch_emptyDocumentLocator()
    {
        long id = 1_700;

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModel, vector );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.search( embeddingVector, "" ));

            assertEquals( "Document locator must not be empty.", exception.getMessage() );
        }
    }

    @Test
    void testSearch_success() throws Exception
    {
        long id = 1_800;
        String testName = "testSearch_success";

        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        ImmutableDoubleArray vector = TestSupport.getVector( id, this.mockEmbeddingModel );
        EmbeddingVector embeddingVector = new EmbeddingVector( id, this.mockEmbeddingModel, vector );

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

        Common.Filter filter = Common.Filter
                .newBuilder()
                .addMust( ConditionFactory.matchKeyword( "document_locators", testName ))
                .build();

        Points.QueryPoints query = Points.QueryPoints.newBuilder()
                .setCollectionName( this.getCollectionName() )
                .setQuery( QueryFactory.nearest( vector.toFloatArray() ))
                .setFilter( filter )
                .build();

        List< Points.ScoredPoint > scoredPoints = new LinkedList<>();
        scoredPoints.add( this.mockScoredPoint( resultId1, resultScore1 ));
        scoredPoints.add( this.mockScoredPoint( resultId2, resultScore2 ));
        scoredPoints.add( this.mockScoredPoint( resultId3, resultScore3 ));

        when( this.mockQdrantClient.queryAsync( query )).thenReturn( this.mockScoredPointsListenableFuture );
        when( this.mockScoredPointsListenableFuture.get() ).thenReturn( scoredPoints );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            List< SearchResult > actualResults = qdrantService.search( embeddingVector, testName );
            assertThat( actualResults ).as( "Search Results" ).containsExactlyElementsOf( expectedResults );
        }
    }

    @Test
    void testCollectionExists_nullEmbeddingModel()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.collectionExists( null ));

            assertEquals( "Embedding model must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testCollectionExists_success() throws Exception
    {
        String testName = "testCollectionExists_success";

        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );
        when( this.mockQdrantClient.collectionExistsAsync( this.getCollectionName() ))
                .thenReturn( this.mockBooleanListenableFuture );
        when( this.mockBooleanListenableFuture.get() ).thenReturn( false, true );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            assertFalse( qdrantService.collectionExists( this.mockEmbeddingModel ));
            assertTrue(  qdrantService.collectionExists( this.mockEmbeddingModel ));
        }
    }

    @Test
    void testCreateCollection_nullEmbeddingModel()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.createCollection( null ));

            assertEquals( "Embedding model must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testCreateCollection_success() throws Exception
    {
        int vectorLength = 10;
        String testName = "testCreateCollection_success";
        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( vectorLength );
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        when( this.mockQdrantClient.createCollectionAsync( any( Collections.CreateCollection.class )))
                .thenReturn( this.mockCollectionResponseListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            qdrantService.createCollection( this.mockEmbeddingModel );
            verify( this.mockCollectionResponseListenableFuture ).get();
        }
    }

    @Test
    void testDeleteCollection_nullEmbeddingModel()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.deleteCollection( null ));

            assertEquals( "Embedding model must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testDeleteCollection_success() throws Exception
    {
        String testName = "testDeleteCollection_success";
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        when( this.mockQdrantClient.deleteCollectionAsync( this.getCollectionName() ))
                .thenReturn( this.mockCollectionResponseListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            qdrantService.deleteCollection( this.mockEmbeddingModel );
            verify( this.mockCollectionResponseListenableFuture ).get();
        }
    }

    @Test
    void testClearCollection_nullEmbeddingModel()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.clearCollection( null ));

            assertEquals( "Embedding model must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testClearCollection_success() throws Exception
    {
        String testName = "testClearCollection_success";
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        when( this.mockQdrantClient.deleteAsync( this.getCollectionName(), Common.Filter.newBuilder().build() ))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            qdrantService.clearCollection( this.mockEmbeddingModel );
            verify( this.mockUpdateResultListenableFuture ).get();
        }
    }

    @Test
    void testCreatePayloadIndex_nullEmbeddingModel()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.createPayloadIndex( null ));

            assertEquals( "Embedding model must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testCreatePayloadIndex_success() throws Exception
    {
        String testName = "testCreatePayloadIndex_success";
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        when( this.mockQdrantClient.createPayloadIndexAsync(
                        this.getCollectionName(),
                        "document_locators",
                        Collections.PayloadSchemaType.Keyword,
                        null, null, null, null ))
                .thenReturn( this.mockUpdateResultListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            qdrantService.createPayloadIndex( this.mockEmbeddingModel );
            verify( this.mockUpdateResultListenableFuture ).get();
        }
    }

    @Test
    void testGetSchemaVersion_nullEmbeddingModel()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.getSchemaVersion( null ));

            assertEquals( "Embedding model must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testGetSchemaVersion_invalidSchemaVersion() throws Exception
    {
        String testName = "testGetSchemaVersion_invalidSchemaVersion";
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        Collections.CollectionInfo collectionInfo_invalidSchemaVersion = Collections.CollectionInfo
                .newBuilder().setConfig( Collections.CollectionConfig.newBuilder().putMetadata(
                        "omegizent_schema_version", ValueFactory.value( "Broken" )))
                .build();

        when( this.mockQdrantClient.getCollectionInfoAsync( this.getCollectionName() ))
                .thenReturn( this.mockCollectionInfoListenableFuture );
        when( this.mockCollectionInfoListenableFuture.get() )
                .thenReturn( collectionInfo_invalidSchemaVersion );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalStateException exception = assertThrowsExactly(
                    IllegalStateException.class,
                    () -> qdrantService.getSchemaVersion( this.mockEmbeddingModel ));

            String expectedMessage = String.format(
                    "QdrantService - Get Schema Version - %s, Invalid Schema Version: string_value: \"Broken\"",
                    this.getCollectionName() );

            assertEquals( expectedMessage, exception.getMessage() );
        }
    }

    @Test
    void testGetSchemaVersion_success() throws Exception
    {
        String testName = "testGetSchemaVersion_success";
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        Collections.CollectionInfo collectionInfo_noSchemaVersion = Collections.CollectionInfo.getDefaultInstance();

        Collections.CollectionInfo collectionInfo_withSchemaVersion = Collections.CollectionInfo
                .newBuilder().setConfig( Collections.CollectionConfig.newBuilder().putMetadata(
                        "omegizent_schema_version", ValueFactory.value( 11L )))
                .build();

        when( this.mockQdrantClient.getCollectionInfoAsync( this.getCollectionName() ))
                .thenReturn( this.mockCollectionInfoListenableFuture );
        when( this.mockCollectionInfoListenableFuture.get() )
                .thenReturn( collectionInfo_noSchemaVersion, collectionInfo_withSchemaVersion );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            assertNull( qdrantService.getSchemaVersion( this.mockEmbeddingModel ));
            assertEquals( 11L, qdrantService.getSchemaVersion( this.mockEmbeddingModel ));
        }
    }

    @Test
    void testSetSchemaVersion_nullEmbeddingModel()
    {
        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            IllegalArgumentException exception = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> qdrantService.setSchemaVersion( null, 7L ));

            assertEquals( "Embedding model must not be null.", exception.getMessage() );
        }
    }

    @Test
    void testSetSchemaVersion_success() throws Exception
    {
        String testName = "testSetSchemaVersion_success";
        when( this.mockEmbeddingModel.getName() ).thenReturn( testName );

        Collections.UpdateCollection updateCollection_nullSchemaVersion = Collections.UpdateCollection
                .newBuilder()
                .setCollectionName( this.getCollectionName() )
                .putMetadata( "omegizent_schema_version", ValueFactory.nullValue() )
                .build();

        Collections.UpdateCollection updateCollection_nonNullSchemaVersion = Collections.UpdateCollection
                .newBuilder()
                .setCollectionName( this.getCollectionName() )
                .putMetadata( "omegizent_schema_version", ValueFactory.value( 42L ))
                .build();

        when( this.mockQdrantClient.updateCollectionAsync( updateCollection_nullSchemaVersion ))
                .thenReturn( this.mockCollectionResponseListenableFuture );
        when( this.mockQdrantClient.updateCollectionAsync( updateCollection_nonNullSchemaVersion ))
                .thenReturn( this.mockCollectionResponseListenableFuture );

        try ( QdrantService qdrantService = this.createQdrantService( false ))
        {
            qdrantService.setSchemaVersion( this.mockEmbeddingModel, null );
            qdrantService.setSchemaVersion( this.mockEmbeddingModel, 42L );

            verify( this.mockCollectionResponseListenableFuture, times( 2 )).get();
        }
    }

    private String getCollectionName()
    {
        return this.collectionNamePrefix + this.mockEmbeddingModel.getName();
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
