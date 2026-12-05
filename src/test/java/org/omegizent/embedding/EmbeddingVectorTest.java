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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith( MockitoExtension.class )
class EmbeddingVectorTest
{
    @Mock private EmbeddingModel mockEmbeddingModel;

    @Test
    void testConstructor_nullEmbeddingModel()
    {
        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        long testId = 67;
        ImmutableDoubleArray testVector = TestSupport.getVector( testId, this.mockEmbeddingModel );

        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new EmbeddingVector( testId, null, testVector ));

        assertEquals( "Embedding model must not be null.", exception.getMessage() );
    }

    @Test
    void testConstructor_invalidVector()
    {
        IllegalArgumentException expectedException = new IllegalArgumentException( "Test Validation Failure" );
        ImmutableDoubleArray testVector = new ImmutableDoubleArray( new double[] {} );

        doThrow( expectedException ).when( this.mockEmbeddingModel ).validateVector( testVector );

        IllegalArgumentException actualException = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new EmbeddingVector( 42, this.mockEmbeddingModel, testVector ));

        assertSame( expectedException, actualException );
    }
}
