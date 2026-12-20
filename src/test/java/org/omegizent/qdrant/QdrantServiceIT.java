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

import org.omegizent.TestSupport;
import org.omegizent.TaskRunner;
import org.omegizent.embedding.EmbeddingModel;
import org.omegizent.embedding.EmbeddingVector;
import org.omegizent.embedding.ImmutableDoubleArray;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.LinkedList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QdrantServiceIT
{
    private final String              collectionNamePrefix = "omegizent_QdrantServiceIT_";
    private final EmbeddingModel      embeddingModel       = EmbeddingModel.TEXT_EMBEDDING_3_SMALL;
    private final QdrantClientFactory qdrantClientFactory  = new QdrantClientFactory();
    private final TaskRunner          taskRunner           = new TaskRunner( 200 );

    @AfterEach
    void tearDown()
    {
        String collectionName = this.collectionNamePrefix + this.embeddingModel.getName();
        TestSupport.deleteCollection( this.qdrantClientFactory, this.taskRunner, collectionName );
    }

    @Test
    void testSearch() throws Exception
    {
        String className           = this.getClass().getSimpleName();
        int    inputCount          = 5;
        float  scoreDeltaThreshold = 0.00001f;

        List< SearchResult > expectedResults = new LinkedList<>();
        expectedResults.add( new SearchResult( 2, 0.67939620f ));
        expectedResults.add( new SearchResult( 1, 0.11987578f ));
        expectedResults.add( new SearchResult( 3, 0.11237586f ));
        expectedResults.add( new SearchResult( 4, 0.07297595f ));
        expectedResults.add( new SearchResult( 5, 0.07286711f ));

        try ( QdrantService qdrantService =
                      new QdrantService( this.collectionNamePrefix, false, this.taskRunner, this.qdrantClientFactory ))
        {
            QdrantInitializer qdrantInitializer = new QdrantInitializer( this.embeddingModel, qdrantService );
            qdrantInitializer.initialize();

            for ( int i = 0; i < inputCount; i++ )
            {
                String resourceName = String.format( "%s-input-%d.json", className, i );
                long id = i + 1;
                ImmutableDoubleArray inputVector = this.getVector( resourceName );
                EmbeddingVector embeddingVector = new EmbeddingVector( id, this.embeddingModel, inputVector );
                qdrantService.upsert( embeddingVector );
            }

            String resourceName = className + "-query.json";
            ImmutableDoubleArray queryVector = this.getVector( resourceName );
            EmbeddingVector queryEmbeddingVector =
                    new EmbeddingVector( inputCount + 1, this.embeddingModel, queryVector );
            List< SearchResult > actualResults = qdrantService.search( queryEmbeddingVector );

            assertEquals( expectedResults.size(), actualResults.size() );
            for ( int i = 0; i < expectedResults.size(); i++ )
            {
                float scoreDelta = Math.abs( expectedResults.get( i ).score() - actualResults.get( i ).score() );
                System.out.printf(
                        "Search Result: %d, Expected ID: %d, Actual ID: %d, " +
                                "Expected Score: %.10f, Actual Score: %.10f, Score Delta: %.10f%n",
                        i,
                        expectedResults.get( i ).id(),
                        actualResults.get( i ).id(),
                        expectedResults.get( i ).score(),
                        actualResults.get( i ).score(),
                        scoreDelta );

                assertEquals( expectedResults.get( i ).id(), actualResults.get( i ).id(), "Search Result ID " + i );
                assertThat( scoreDelta ).as( "Score Delta " + i ).isLessThanOrEqualTo( scoreDeltaThreshold );
            }

            qdrantService.clearCollection( this.embeddingModel );
            assertEquals( 0, qdrantService.search( queryEmbeddingVector ).size() );
        }
    }

    @Test
    void testDeleteCollection()
    {
        try ( QdrantService qdrantService =
                      new QdrantService( this.collectionNamePrefix, false, this.taskRunner, this.qdrantClientFactory ))
        {
            assertFalse( qdrantService.collectionExists( this.embeddingModel ));
            qdrantService.createCollection( this.embeddingModel );
            assertTrue( qdrantService.collectionExists( this.embeddingModel ));
            qdrantService.deleteCollection( this.embeddingModel );
            assertFalse( qdrantService.collectionExists( this.embeddingModel ));
            qdrantService.createCollection( this.embeddingModel );
            assertTrue( qdrantService.collectionExists( this.embeddingModel ));
        }
    }

    @Test
    void testSchemaVersion()
    {
        try ( QdrantService qdrantService =
                      new QdrantService( this.collectionNamePrefix, false, this.taskRunner, this.qdrantClientFactory ))
        {
            qdrantService.createCollection( this.embeddingModel );

            assertNull( qdrantService.getSchemaVersion( this.embeddingModel ));
            qdrantService.setSchemaVersion( this.embeddingModel, 42L );
            assertEquals( 42L, qdrantService.getSchemaVersion( this.embeddingModel ));
            qdrantService.setSchemaVersion( this.embeddingModel, 67L );
            assertEquals( 67L, qdrantService.getSchemaVersion( this.embeddingModel ));
            qdrantService.setSchemaVersion( this.embeddingModel, null );
            assertNull( qdrantService.getSchemaVersion( this.embeddingModel ));
        }
    }

    private ImmutableDoubleArray getVector( String resourceName ) throws Exception
    {
        try ( InputStream resourceStream = this.getClass().getResourceAsStream( resourceName ))
        {
            return new ImmutableDoubleArray( TestSupport.readInputStream( resourceStream ));
        }
    }
}
