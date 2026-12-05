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

package org.omegizent.embedding;

import org.omegizent.TestSupport;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

class EmbeddingModelTest
{
    @Test
    void testValidateVector_nullVector()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> EmbeddingModel.TEXT_EMBEDDING_3_SMALL.validateVector( null ));

        assertEquals( "Vector must not be null.", exception.getMessage() );
    }

    @Test
    void testValidateVector_incorrectVectorLength()
    {
        ImmutableDoubleArray textEmbedding3SmallVector =
                TestSupport.getVector( 100, EmbeddingModel.TEXT_EMBEDDING_3_SMALL );

        ImmutableDoubleArray textEmbedding3LargeVector =
                TestSupport.getVector( 200, EmbeddingModel.TEXT_EMBEDDING_3_LARGE );

        IllegalArgumentException exception;

        exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> EmbeddingModel.TEXT_EMBEDDING_3_SMALL.validateVector( textEmbedding3LargeVector ));

        assertEquals(
                "Vector length must match embedding model vector length. Expected: 1,536, Actual: 3,072",
                exception.getMessage() );

        exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> EmbeddingModel.TEXT_EMBEDDING_3_LARGE.validateVector( textEmbedding3SmallVector ));

        assertEquals(
                "Vector length must match embedding model vector length. Expected: 3,072, Actual: 1,536",
                exception.getMessage() );
    }

    @Test
    void testValidateVector_success()
    {
        for ( EmbeddingModel embeddingModel : EmbeddingModel.values() )
        {
            embeddingModel.validateVector( TestSupport.getVector( embeddingModel.getId(), embeddingModel ));
        }
    }
}
