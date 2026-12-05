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

import org.omegizent.ConsoleLogger;
import org.omegizent.TestSupport;
import org.omegizent.generated.jooq.tables.records.EmbeddingRecord;

import org.jooq.DSLContext;
import org.jooq.InsertReturningStep;
import org.jooq.InsertValuesStep3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.omegizent.generated.jooq.Tables.EMBEDDING;

@ExtendWith( MockitoExtension.class )
class EmbeddingCacheServiceTest
{
    @Mock private DSLContext                                                 mockDSLContext;
    @Mock private ConsoleLogger                                              mockConsoleLogger;
    @Mock private EmbeddingModel                                             mockEmbeddingModel;
    @Mock private InsertValuesStep3< EmbeddingRecord, Long, String, String > mockInsertValuesStep3;
    @Mock private InsertReturningStep< EmbeddingRecord >                     mockReturningStep;

    @Test
    void testConstructor_nullDSLContext()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new EmbeddingCacheService( false, null, this.mockConsoleLogger ));

        assertEquals( "DSL context must not be null.", exception.getMessage() );
    }

    @Test
    void testConstructor_nullConsoleLogger()
    {
        @SuppressWarnings( "DataFlowIssue" )
        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> new EmbeddingCacheService( false, this.mockDSLContext, null ));

        assertEquals( "Console logger must not be null.", exception.getMessage() );
    }

    @Test
    void testGetEmbedding_nullEmbeddingModel()
    {
        String testInput = "Null Embedding Model";

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> embeddingCacheService.getEmbedding( null, testInput ));

        assertEquals( "Embedding model must not be null.", exception.getMessage() );
    }

    @Test
    void testGetEmbedding_nullInput()
    {
        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> embeddingCacheService.getEmbedding( this.mockEmbeddingModel, null ));

        assertEquals( "Input must not be null.", exception.getMessage() );
    }

    @Test
    void testGetEmbedding_emptyInput()
    {
        String testInput = "";

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> embeddingCacheService.getEmbedding( this.mockEmbeddingModel, testInput ));

        assertEquals( "Input must not be empty.", exception.getMessage() );
    }

    @Test
    void testGetEmbedding_cacheHit()
    {
        when( this.mockEmbeddingModel.getId() ).thenReturn( 100L );
        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        long testId = 42;
        String testInput = "Cache Hit";
        ImmutableDoubleArray testVector = TestSupport.getVector( testId, this.mockEmbeddingModel );
        EmbeddingVector testEmbeddingVector = new EmbeddingVector( testId, this.mockEmbeddingModel, testVector );

        EmbeddingRecord testEmbeddingRecord =
                new EmbeddingRecord( testId, this.mockEmbeddingModel.getId(), testInput, testVector.toString() );

        when( this.mockDSLContext.fetchOne(
                        EMBEDDING,
                        EMBEDDING.EMBEDDING_MODEL_ID.eq( this.mockEmbeddingModel.getId() ),
                        EMBEDDING.INPUT.eq( testInput )))
                .thenReturn( testEmbeddingRecord );

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        assertEquals( testEmbeddingVector, embeddingCacheService.getEmbedding( this.mockEmbeddingModel, testInput ));
    }

    @Test
    void testGetEmbedding_cacheMiss()
    {
        when( this.mockEmbeddingModel.getId() ).thenReturn( 200L );

        String testInput = "Cache Miss";

        when( this.mockDSLContext.fetchOne(
                        EMBEDDING,
                        EMBEDDING.EMBEDDING_MODEL_ID.eq( this.mockEmbeddingModel.getId() ),
                        EMBEDDING.INPUT.eq( testInput )))
                .thenReturn( null );

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        assertNull( embeddingCacheService.getEmbedding( this.mockEmbeddingModel, testInput ));
    }

    @Test
    void testCacheEmbedding_nullEmbeddingModel()
    {
        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray testVector = TestSupport.getVector( 67, this.mockEmbeddingModel );
        String testInput = "Null Embedding Model";

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> embeddingCacheService.cacheEmbedding( null, testInput, testVector ));

        assertEquals( "Embedding model must not be null.", exception.getMessage() );
    }

    @Test
    void testCacheEmbedding_nullInput()
    {
        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray testVector = TestSupport.getVector( 420, this.mockEmbeddingModel );

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> embeddingCacheService.cacheEmbedding( this.mockEmbeddingModel, null, testVector ));

        assertEquals( "Input must not be null.", exception.getMessage() );
    }

    @Test
    void testCacheEmbedding_emptyInput()
    {
        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray testVector = TestSupport.getVector( 123, this.mockEmbeddingModel );
        String testInput = "";

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> embeddingCacheService.cacheEmbedding( this.mockEmbeddingModel, testInput, testVector ));

        assertEquals( "Input must not be empty.", exception.getMessage() );
    }

    @Test
    void testCacheEmbedding_invalidVector()
    {
        IllegalArgumentException expectedException = new IllegalArgumentException( "Test Validation Failure" );
        ImmutableDoubleArray testVector = new ImmutableDoubleArray( new double[] {} );
        String testInput = "Invalid Vector";

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        doThrow( expectedException ).when( this.mockEmbeddingModel ).validateVector( testVector );

        IllegalArgumentException actualException = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> embeddingCacheService.cacheEmbedding( this.mockEmbeddingModel, testInput, testVector ));

        assertSame( expectedException, actualException );
    }

    @Test
    void testCacheEmbedding_duplicate()
    {
        when( this.mockEmbeddingModel.getId() ).thenReturn( 300L );
        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        ImmutableDoubleArray testVector = TestSupport.getVector( 456, this.mockEmbeddingModel );
        String testInput = "Duplicate Input";

        this.mockCacheEmbedding( this.mockEmbeddingModel, testInput, testVector );
        when( this.mockReturningStep.execute() ).thenReturn( 0 );

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        IllegalArgumentException exception = assertThrowsExactly(
                IllegalArgumentException.class,
                () -> embeddingCacheService.cacheEmbedding( this.mockEmbeddingModel, testInput, testVector ));

        assertEquals( "Input must not be a duplicate.", exception.getMessage() );
    }

    @Test
    void testCacheEmbedding_success()
    {
        when( this.mockEmbeddingModel.getId() ).thenReturn( 400L );
        when( this.mockEmbeddingModel.getVectorLength() ).thenReturn( 10 );

        long testId = 1_042;
        ImmutableDoubleArray testVector = TestSupport.getVector( testId, this.mockEmbeddingModel );
        String testInput = "Cache Embedding Success";

        this.mockCacheEmbedding( this.mockEmbeddingModel, testInput, testVector );
        when( this.mockReturningStep.execute() ).thenReturn( 1 );
        when( this.mockDSLContext.lastID() ).thenReturn( BigInteger.valueOf( testId ));

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( true, this.mockDSLContext, this.mockConsoleLogger );

        EmbeddingVector expectedEmbeddingVector = new EmbeddingVector( testId, this.mockEmbeddingModel, testVector );
        EmbeddingVector actualEmbeddingVector =
                embeddingCacheService.cacheEmbedding( this.mockEmbeddingModel, testInput, testVector );

        assertEquals( expectedEmbeddingVector, actualEmbeddingVector );

        verify( this.mockConsoleLogger ).println( "Cache New Embedding, ID: 1,042" );
        verifyNoMoreInteractions( this.mockConsoleLogger );
    }

    @Test
    void testGetInput_notFound()
    {
        long testId = 1_234;

        when( this.mockDSLContext.fetchValue( EMBEDDING.INPUT, EMBEDDING.ID.eq( testId ))).thenReturn( null );

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        RuntimeException exception = assertThrowsExactly(
                RuntimeException.class,
                () -> embeddingCacheService.getInput( testId ));

        assertEquals( "Unable to find embedding with id: 1,234", exception.getMessage() );
    }

    @Test
    void testGetInput_success()
    {
        String testInput = "Test Input";
        long testId = 42;

        when( this.mockDSLContext.fetchValue( EMBEDDING.INPUT, EMBEDDING.ID.eq( testId ))).thenReturn( testInput );

        EmbeddingCacheService embeddingCacheService =
                new EmbeddingCacheService( false, this.mockDSLContext, this.mockConsoleLogger );

        assertEquals( testInput, embeddingCacheService.getInput( testId ));
    }

    private void mockCacheEmbedding( EmbeddingModel embeddingModel, String input, ImmutableDoubleArray vector )
    {
        when( this.mockDSLContext.insertInto(
                        EMBEDDING,
                        EMBEDDING.EMBEDDING_MODEL_ID,
                        EMBEDDING.INPUT,
                        EMBEDDING.VECTOR ))
                .thenReturn( this.mockInsertValuesStep3 );

        when( this.mockInsertValuesStep3.values( embeddingModel.getId(), input, vector.toString() ))
                .thenReturn( this.mockInsertValuesStep3 );

        when( this.mockInsertValuesStep3.onDuplicateKeyIgnore() ).thenReturn( this.mockReturningStep );
    }
}
