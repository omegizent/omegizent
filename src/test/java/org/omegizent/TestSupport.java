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

package org.omegizent;

import org.omegizent.embedding.EmbeddingModel;
import org.omegizent.embedding.ImmutableDoubleArray;
import org.omegizent.qdrant.QdrantClientFactory;

import io.qdrant.client.QdrantClient;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertNotNull;

public class TestSupport
{
    private TestSupport() {}

    public static ImmutableDoubleArray getVector( long seed, EmbeddingModel embeddingModel )
    {
        int length = embeddingModel.getVectorLength();
        if ( length <= 0 )
            throw new IllegalArgumentException( "Embedding model vector length must be greater than zero." );

        Random random = new Random( seed );
        double[] vector = new double[ length ];
        for ( int i = 0; i < length; i++ ) vector[ i ] = random.nextDouble( -1.0, 1.0 );
        return new ImmutableDoubleArray( vector );
    }

    public static String readInputStream( InputStream inputStream )
    {
        if ( inputStream == null ) throw new IllegalArgumentException( "Input stream must not be null." );

        try { return new String( inputStream.readAllBytes() ); }
        catch ( IOException e ) { throw new RuntimeException( "Failed to read from input stream.", e ); }
    }

    public static Path copyResource(
            Class< ? > resourceClass, String resourceSuffix, Path destination ) throws IOException
    {
        String resourceName = resourceClass.getSimpleName() + resourceSuffix;
        Path   resourcePath = destination.resolve( resourceName );

        try ( InputStream resourceStream = resourceClass.getResourceAsStream( resourceName ))
        {
            assertNotNull( resourceStream, "Missing Resource: " + resourceName );
            Files.copy( resourceStream, resourcePath );
        }

        return resourcePath;
    }

    public static void deleteCollection(
            QdrantClientFactory qdrantClientFactory,
            TaskRunner          taskRunner,
            String              collectionName )
    {
        String taskName = TestSupport.class.getSimpleName() + " - Delete Collection - " + collectionName;

        try ( QdrantClient qdrantClient = qdrantClientFactory.create() )
        {
            taskRunner.run(
                    taskName, false,
                    () -> qdrantClient.deleteCollectionAsync( collectionName ).get() );
        }
    }
}
