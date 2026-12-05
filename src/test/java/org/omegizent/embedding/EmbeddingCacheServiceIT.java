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

import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

class EmbeddingCacheServiceIT
{
    @Test
    void testCache( @TempDir Path tempDir ) throws Exception
    {
        String input = "Integration Test Input";
        EmbeddingModel smallModel = EmbeddingModel.TEXT_EMBEDDING_3_SMALL;
        EmbeddingModel largeModel = EmbeddingModel.TEXT_EMBEDDING_3_LARGE;
        ImmutableDoubleArray smallVector = TestSupport.getVector( 10, smallModel );
        ImmutableDoubleArray largeVector = TestSupport.getVector( 20, largeModel );
        SQLiteConnectionFactory sqLiteConnectionFactory = new SQLiteConnectionFactory( tempDir );

        try ( Connection connection = sqLiteConnectionFactory.create() )
        {
            EmbeddingCacheService embeddingCacheService = new EmbeddingCacheService( DSL.using( connection ));

            // verify null result when getting embeddings prior to caching
            assertNull( embeddingCacheService.getEmbedding( smallModel, input ));
            assertNull( embeddingCacheService.getEmbedding( largeModel, input ));

            // verify correct result when caching embedding using small model
            EmbeddingVector insertedSmallEmbedding =
                    embeddingCacheService.cacheEmbedding( smallModel, input, smallVector );
            EmbeddingVector expectedSmallEmbedding =
                    new EmbeddingVector( insertedSmallEmbedding.id(), smallModel, smallVector );
            assertEquals( expectedSmallEmbedding, insertedSmallEmbedding );

            // verify null result when getting embedding using large model after caching embedding using small model
            assertNull( embeddingCacheService.getEmbedding( largeModel, input ));

            // verify correct result when caching embedding using large model
            EmbeddingVector insertedLargeEmbedding =
                    embeddingCacheService.cacheEmbedding( largeModel, input, largeVector );
            EmbeddingVector expectedLargeEmbedding =
                    new EmbeddingVector( insertedLargeEmbedding.id(), largeModel, largeVector );
            assertEquals( expectedLargeEmbedding, insertedLargeEmbedding );

            // verify small embedding id differs from large embedding id
            assertNotEquals( insertedSmallEmbedding.id(), insertedLargeEmbedding.id() );

            // verify correct result when getting input using either embedding id
            assertEquals( input, embeddingCacheService.getInput( insertedSmallEmbedding.id() ));
            assertEquals( input, embeddingCacheService.getInput( insertedLargeEmbedding.id() ));

            // verify correct result when getting embedding using either model
            assertEquals( expectedSmallEmbedding, embeddingCacheService.getEmbedding( smallModel, input ));
            assertEquals( expectedLargeEmbedding, embeddingCacheService.getEmbedding( largeModel, input ));

            // verify exception thrown when caching duplicate embedding using small model
            IllegalArgumentException smallException = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> embeddingCacheService.cacheEmbedding( smallModel, input, smallVector ));
            assertEquals( "Input must not be a duplicate.", smallException.getMessage() );

            // verify exception thrown when caching duplicate embedding using large model
            IllegalArgumentException largeException = assertThrowsExactly(
                    IllegalArgumentException.class,
                    () -> embeddingCacheService.cacheEmbedding( largeModel, input, largeVector ));
            assertEquals( "Input must not be a duplicate.", largeException.getMessage() );
        }
    }
}
