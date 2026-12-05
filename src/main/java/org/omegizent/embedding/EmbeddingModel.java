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

public enum EmbeddingModel
{
    TEXT_EMBEDDING_3_SMALL( 1, "text-embedding-3-small", 1_536 ),
    TEXT_EMBEDDING_3_LARGE( 2, "text-embedding-3-large", 3_072 );

    private final long   id;
    private final String name;
    private final int    vectorLength;

    EmbeddingModel( long id, String name, int vectorLength )
    {
        this.id           = id;
        this.name         = name;
        this.vectorLength = vectorLength;
    }

    public long getId()
    {
        return this.id;
    }

    public String getName()
    {
        return this.name;
    }

    public int getVectorLength()
    {
        return this.vectorLength;
    }

    void validateVector( ImmutableDoubleArray vector )
    {
        if ( vector == null ) throw new IllegalArgumentException( "Vector must not be null." );

        int expectedVectorLength = this.vectorLength;
        int actualVectorLength = vector.length();

        if ( expectedVectorLength != actualVectorLength )
        {
            throw new IllegalArgumentException( String.format(
                    "Vector length must match embedding model vector length. Expected: %,d, Actual: %,d",
                    expectedVectorLength, actualVectorLength ));
        }
    }
}
