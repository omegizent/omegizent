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

public class QdrantInitializer
{
    private static final long SCHEMA_VERSION = 2;

    private final EmbeddingModel embeddingModel;
    private final QdrantService  qdrantService;

    public QdrantInitializer( EmbeddingModel embeddingModel, QdrantService qdrantService )
    {
        if ( embeddingModel == null ) throw new IllegalArgumentException( "Embedding model must not be null." );
        if ( qdrantService == null ) throw new IllegalArgumentException( "Qdrant service must not be null." );

        this.embeddingModel = embeddingModel;
        this.qdrantService  = qdrantService;
    }

    public void initialize()
    {
        if ( this.qdrantService.collectionExists( this.embeddingModel ))
        {
            Long schemaVersion = this.qdrantService.getSchemaVersion( this.embeddingModel );

            if ( schemaVersion != null )
            {
                if ( schemaVersion == QdrantInitializer.SCHEMA_VERSION )
                {
                    this.qdrantService.clearCollection( this.embeddingModel );
                    return;
                }

                if ( schemaVersion > QdrantInitializer.SCHEMA_VERSION )
                    throw new IllegalStateException( "Unsupported Schema Version: " + schemaVersion );
            }

            this.qdrantService.deleteCollection( this.embeddingModel );
        }

        this.qdrantService.createCollection( this.embeddingModel );
        this.qdrantService.createPayloadIndex( this.embeddingModel );
        this.qdrantService.setSchemaVersion( this.embeddingModel, QdrantInitializer.SCHEMA_VERSION );
    }
}
