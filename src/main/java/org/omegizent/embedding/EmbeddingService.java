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

import org.omegizent.openai.EmbeddingApiService;

public class EmbeddingService
{
    private final EmbeddingModel        embeddingModel;
    private final EmbeddingCacheService embeddingCacheService;
    private final EmbeddingApiService   embeddingApiService;

    public EmbeddingService( EmbeddingCacheService embeddingCacheService, EmbeddingApiService embeddingApiService )
    {
        EmbeddingModel embeddingModel = EmbeddingModel.TEXT_EMBEDDING_3_LARGE;

        this( embeddingModel, embeddingCacheService, embeddingApiService );
    }

    /**
     * Allows the default configuration to be overridden, primarily to support testing.
     */
    public EmbeddingService(
            EmbeddingModel embeddingModel,
            EmbeddingCacheService embeddingCacheService,
            EmbeddingApiService embeddingApiService )
    {
        if ( embeddingModel == null ) throw new IllegalArgumentException( "Embedding model must not be null." );
        if ( embeddingCacheService == null )
            throw new IllegalArgumentException( "Embedding cache service must not be null." );
        if ( embeddingApiService == null )
            throw new IllegalArgumentException( "Embedding API service must not be null." );

        this.embeddingModel        = embeddingModel;
        this.embeddingCacheService = embeddingCacheService;
        this.embeddingApiService   = embeddingApiService;
    }

    public EmbeddingVector getEmbedding( String input )
    {
        EmbeddingVector embeddingVector = this.embeddingCacheService.getEmbedding( this.embeddingModel, input );
        if ( embeddingVector != null ) return embeddingVector;

        ImmutableDoubleArray vector = this.embeddingApiService.getEmbeddingVector( this.embeddingModel, input );
        return this.embeddingCacheService.cacheEmbedding( this.embeddingModel, input, vector );
    }
}
