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

import io.qdrant.client.QdrantClient;
import io.qdrant.client.VectorsFactory;
import io.qdrant.client.grpc.Collections;
import io.qdrant.client.grpc.Points;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.qdrant.client.PointIdFactory.id;
import static io.qdrant.client.QueryFactory.nearest;

public class QdrantService implements AutoCloseable
{
    private final String                collectionNamePrefix;
    private final boolean               logSummary;
    private final TaskRunner            taskRunner;
    private final QdrantClient          qdrantClient;
    private final Set< EmbeddingModel > initializedCollections;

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
            String collectionNamePrefix,
            boolean logSummary,
            TaskRunner taskRunner,
            QdrantClientFactory qdrantClientFactory )
    {
        if ( collectionNamePrefix == null )
            throw new IllegalArgumentException( "Collection name prefix must not be null." );
        if ( taskRunner == null ) throw new IllegalArgumentException( "Task runner must not be null." );
        if ( qdrantClientFactory == null )
            throw new IllegalArgumentException( "Qdrant client factory must not be null." );

        this.collectionNamePrefix   = collectionNamePrefix;
        this.logSummary             = logSummary;
        this.taskRunner             = taskRunner;
        this.qdrantClient           = qdrantClientFactory.create();
        this.initializedCollections = new HashSet<>();
    }

    public void close()
    {
        this.qdrantClient.close();
    }

    public void upsert( EmbeddingVector embeddingVector )
    {
        if ( embeddingVector == null ) throw new IllegalArgumentException( "Embedding vector must not be null." );

        EmbeddingModel embeddingModel = embeddingVector.embeddingModel();
        this.initializeCollection( embeddingModel );

        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = "Qdrant - Upsert Point - " + collectionName;
        String startMessage = String.format( "Point ID: %,d", embeddingVector.id() );

        Points.PointStruct point = Points.PointStruct.newBuilder()
                .setId( id( embeddingVector.id() ))
                .setVectors( VectorsFactory.vectors( embeddingVector.vector().toFloatArray() ))
                .build();

        this.taskRunner.run(
                taskName, startMessage, this.logSummary,
                () -> this.qdrantClient.upsertAsync( collectionName, List.of( point )).get() );
    }

    public List< SearchResult > search( EmbeddingVector embeddingVector )
    {
        if ( embeddingVector == null ) throw new IllegalArgumentException( "Embedding vector must not be null." );

        EmbeddingModel embeddingModel = embeddingVector.embeddingModel();
        this.initializeCollection( embeddingModel );

        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = "Qdrant - Search - " + collectionName;

        Points.QueryPoints query = Points.QueryPoints.newBuilder()
                .setCollectionName( collectionName )
                .setQuery( nearest( embeddingVector.vector().toFloatArray() ))
                .build();

        List< Points.ScoredPoint > points = this.taskRunner.get(
                taskName, this.logSummary,
                () -> this.qdrantClient.queryAsync( query ).get() );
        if ( points == null ) throw new RuntimeException( taskName + ", Null Returned" );

        return points.stream().map( point -> new SearchResult( point.getId().getNum(), point.getScore() )).toList();
    }

    private void initializeCollection( EmbeddingModel embeddingModel )
    {
        if ( this.initializedCollections.contains( embeddingModel )) return;
        if ( this.collectionExists( embeddingModel )) this.deleteCollection( embeddingModel );
        this.createCollection( embeddingModel );
        this.initializedCollections.add( embeddingModel );
    }

    private boolean collectionExists( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = "Qdrant - Check Collection Exists - " + collectionName;

        Boolean exists = this.taskRunner.get(
                taskName, this.logSummary,
                () -> this.qdrantClient.collectionExistsAsync( collectionName ).get() );

        if ( exists == null ) throw new RuntimeException( taskName + ", Returned Null" );
        return exists;
    }

    private void deleteCollection( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = "Qdrant - Delete Collection - " + collectionName;

        Collections.CollectionOperationResponse response = this.taskRunner.get(
                taskName, this.logSummary,
                () -> this.qdrantClient.deleteCollectionAsync( collectionName ).get() );

        if ( response == null ) throw new RuntimeException( taskName + ", Returned Null" );
        if ( !response.getResult() ) throw new RuntimeException( taskName + ", Failed" );
    }

    private void createCollection( EmbeddingModel embeddingModel )
    {
        String collectionName = this.getCollectionName( embeddingModel );
        String taskName = "Qdrant - Create Collection - " + collectionName;

        Collections.VectorParams vectorParams = Collections.VectorParams.newBuilder()
                .setDistance( Collections.Distance.Cosine )
                .setSize( embeddingModel.getVectorLength() )
                .build();

        Collections.CollectionOperationResponse response = this.taskRunner.get(
                taskName, this.logSummary,
                () -> this.qdrantClient.createCollectionAsync( collectionName, vectorParams ).get() );

        if ( response == null ) throw new RuntimeException( taskName + ", Returned Null" );
        if ( !response.getResult() ) throw new RuntimeException( taskName + ", Failed" );
    }

    private String getCollectionName( EmbeddingModel embeddingModel )
    {
        return this.collectionNamePrefix + embeddingModel.getName();
    }
}
