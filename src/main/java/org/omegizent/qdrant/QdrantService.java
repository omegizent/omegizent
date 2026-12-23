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

import org.omegizent.TaskRunner;
import org.omegizent.embedding.EmbeddingModel;
import org.omegizent.embedding.EmbeddingVector;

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

import java.util.List;
import java.util.Map;

public class QdrantService implements AutoCloseable
{
    private static final String SCHEMA_VERSION_METADATA_KEY = "omegizent_schema_version";
    private static final String DOCUMENT_LOCATORS_PAYLOAD_KEY = "document_locators";

    private final String       collectionNamePrefix;
    private final boolean      logSummary;
    private final TaskRunner   taskRunner;
    private final QdrantClient qdrantClient;

    public QdrantService()
    {
        String              collectionNamePrefix = "omegizent_";
        boolean             logSummary           = false;
        TaskRunner          taskRunner           = new TaskRunner( 200 );
        QdrantClientFactory qdrantClientFactory  = new QdrantClientFactory();

        this( collectionNamePrefix, logSummary, taskRunner, qdrantClientFactory );
    }

    /**
     * Allows the default configuration to be overridden, primarily to support testing.
     */
    public QdrantService(
            String              collectionNamePrefix,
            boolean             logSummary,
            TaskRunner          taskRunner,
            QdrantClientFactory qdrantClientFactory )
    {
        if ( collectionNamePrefix == null )
            throw new IllegalArgumentException( "Collection name prefix must not be null." );
        if ( taskRunner == null ) throw new IllegalArgumentException( "Task runner must not be null." );
        if ( qdrantClientFactory == null )
            throw new IllegalArgumentException( "Qdrant client factory must not be null." );

        this.collectionNamePrefix = collectionNamePrefix;
        this.logSummary           = logSummary;
        this.taskRunner           = taskRunner;
        this.qdrantClient         = qdrantClientFactory.create();
    }

    public void close()
    {
        this.qdrantClient.close();
    }

    public void upsert( EmbeddingVector embeddingVector, List< String > documentLocatorList )
    {
        if ( embeddingVector == null ) throw new IllegalArgumentException( "Embedding vector must not be null." );
        if ( documentLocatorList == null )
            throw new IllegalArgumentException( "Document locator list must not be null." );
        if ( documentLocatorList.isEmpty() )
            throw new IllegalArgumentException( "Document locator list must not be empty." );

        for ( String documentLocator : documentLocatorList )
        {
            if ( documentLocator == null )
                throw new IllegalArgumentException(
                        "Document locator list must not contain a null document locator." );
            if ( documentLocator.isEmpty() )
                throw new IllegalArgumentException(
                        "Document locator list must not contain an empty document locator." );
        }

        EmbeddingModel embeddingModel = embeddingVector.embeddingModel();
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Upsert - " + collectionName;
        String startMessage = String.format( "Point ID: %,d", embeddingVector.id() );

        JsonWithInt.Value documentLocators =
                ValueFactory.list( documentLocatorList.stream().map( ValueFactory::value ).toList() );

        Map< String, JsonWithInt.Value > payload =
                Map.of( QdrantService.DOCUMENT_LOCATORS_PAYLOAD_KEY, documentLocators );

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( PointIdFactory.id( embeddingVector.id() ))
                .setVectors( VectorsFactory.vectors( embeddingVector.vector().toFloatArray() ))
                .putAllPayload( payload )
                .build();

        this.taskRunner.run(
                taskName, startMessage, this.logSummary,
                () -> this.qdrantClient.upsertAsync( collectionName, List.of( point )).get() );
    }

    public List< SearchResult > search( EmbeddingVector embeddingVector, String documentLocator )
    {
        if ( embeddingVector == null ) throw new IllegalArgumentException( "Embedding vector must not be null." );
        if ( documentLocator == null ) throw new IllegalArgumentException( "Document locator must not be null." );
        if ( documentLocator.isEmpty() ) throw new IllegalArgumentException( "Document locator must not be empty." );

        EmbeddingModel embeddingModel = embeddingVector.embeddingModel();
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Search - " + collectionName;

        Common.Condition documentLocatorCondition =
                ConditionFactory.matchKeyword( QdrantService.DOCUMENT_LOCATORS_PAYLOAD_KEY, documentLocator );

        Common.Filter documentLocatorFilter =
                Common.Filter.newBuilder().addMust( documentLocatorCondition ).build();

        Points.QueryPoints query = Points.QueryPoints.newBuilder()
                .setCollectionName( collectionName )
                .setQuery( QueryFactory.nearest( embeddingVector.vector().toFloatArray() ))
                .setFilter( documentLocatorFilter )
                .build();

        List< Points.ScoredPoint > points = this.taskRunner.get(
                taskName, this.logSummary,
                () -> this.qdrantClient.queryAsync( query ).get() );

        return points
                .stream()
                .map( point -> new SearchResult( point.getId().getNum(), point.getScore() ))
                .toList();
    }

    boolean collectionExists( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Collection Exists - " + collectionName;

        return this.taskRunner.get(
                taskName, this.logSummary,
                () -> this.qdrantClient.collectionExistsAsync( collectionName ).get() );
    }

    void createCollection( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Create Collection - " + collectionName;

        Collections.VectorParams vectorParams = Collections.VectorParams
                .newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( embeddingModel.getVectorLength() )
                .build();

        Collections.VectorsConfig vectorsConfig = Collections.VectorsConfig
                .newBuilder()
                .setParams( vectorParams )
                .build();

        Collections.StrictModeConfig strictModeConfig = Collections.StrictModeConfig
                .newBuilder()
                .setEnabled( true )
                .setUnindexedFilteringRetrieve( false )
                .build();

        Collections.CreateCollection createCollection = Collections.CreateCollection
                .newBuilder()
                .setCollectionName( collectionName )
                .setVectorsConfig( vectorsConfig )
                .setStrictModeConfig( strictModeConfig )
                .build();

        this.taskRunner.run(
                taskName, this.logSummary,
                () -> this.qdrantClient.createCollectionAsync( createCollection ).get() );
    }

    void deleteCollection( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Delete Collection - " + collectionName;

        this.taskRunner.run(
                taskName, this.logSummary,
                () -> this.qdrantClient.deleteCollectionAsync( collectionName ).get() );
    }

    void clearCollection( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Clear Collection - " + collectionName;

        this.taskRunner.run(
                taskName, this.logSummary,
                () -> this.qdrantClient.deleteAsync( collectionName, Common.Filter.newBuilder().build() ).get() );
    }

    void createPayloadIndex( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Create Payload Index - " + collectionName;

        this.taskRunner.run(
                taskName, this.logSummary,
                () -> this.qdrantClient
                        .createPayloadIndexAsync(
                                collectionName,
                                QdrantService.DOCUMENT_LOCATORS_PAYLOAD_KEY,
                                Collections.PayloadSchemaType.Keyword,
                                null, null, null, null )
                        .get() );
    }

    Long getSchemaVersion( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Get Schema Version - " + collectionName;

        Collections.CollectionInfo collectionInfo = this.taskRunner.get(
                taskName, this.logSummary,
                () -> this.qdrantClient.getCollectionInfoAsync( collectionName ).get() );

        JsonWithInt.Value value =
                collectionInfo.getConfig().getMetadataMap().get( QdrantService.SCHEMA_VERSION_METADATA_KEY );

        if ( value == null ) return null;

        if ( !value.hasIntegerValue() )
            throw new IllegalStateException( taskName + ", Invalid Schema Version: " + value.toString().trim() );

        return value.getIntegerValue();
    }

    void setSchemaVersion( EmbeddingModel embeddingModel, Long schemaVersion )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = this.getClass().getSimpleName() + " - Set Schema Version - " + collectionName;

        JsonWithInt.Value value = schemaVersion == null
                ? ValueFactory.nullValue()
                : ValueFactory.value( schemaVersion );

        Collections.UpdateCollection updateCollection = Collections.UpdateCollection
                .newBuilder()
                .setCollectionName( collectionName )
                .putMetadata( QdrantService.SCHEMA_VERSION_METADATA_KEY, value )
                .build();

        this.taskRunner.run(
                taskName, this.logSummary,
                () -> this.qdrantClient.updateCollectionAsync( updateCollection ).get() );
    }

    private String getCollectionName( EmbeddingModel embeddingModel )
    {
        if ( embeddingModel == null ) throw new IllegalArgumentException( "Embedding model must not be null." );
        return this.collectionNamePrefix + embeddingModel.getName();
    }
}
