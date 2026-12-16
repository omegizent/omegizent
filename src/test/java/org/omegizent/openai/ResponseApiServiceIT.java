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

package org.omegizent.openai;

import org.omegizent.TestSupport;
import org.omegizent.TaskRunner;
import org.omegizent.embedding.EmbeddingCacheService;
import org.omegizent.embedding.EmbeddingModel;
import org.omegizent.embedding.EmbeddingService;
import org.omegizent.embedding.SQLiteConnectionFactory;
import org.omegizent.ingest.markdown.MarkdownLoader;
import org.omegizent.qdrant.QdrantClientFactory;
import org.omegizent.qdrant.QdrantInitializer;
import org.omegizent.qdrant.QdrantService;

import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResponseApiServiceIT
{
    private final String              collectionNamePrefix = "omegizent_ResponseApiServiceIT_";
    private final EmbeddingModel      embeddingModel       = EmbeddingModel.TEXT_EMBEDDING_3_LARGE;
    private final QdrantClientFactory qdrantClientFactory  = new QdrantClientFactory();
    private final TaskRunner          taskRunner           = new TaskRunner( 200 );

    @AfterEach
    void tearDown()
    {
        String collectionName = this.collectionNamePrefix + this.embeddingModel.getName();
        TestSupport.deleteCollection( this.qdrantClientFactory, this.taskRunner, collectionName );
    }

    @Test
    void testGetResponse( @TempDir Path tempDir ) throws Exception
    {
        String query1 =
                """
                This is an automated integration test verifying successful integration with the OpenAI Responses API. \
                In order for this test to pass \
                you must respond with the correct answer to the question I ask you below as follows:

                Answer: [answer]

                Replace `[answer]` with your answer. \
                Do not add anything else to your response otherwise the test will fail.

                What is the name of this software project?\
                """;

        String query2 =
                """
                This is a continuation of the automated integration test \
                verifying successful integration with the OpenAI Responses API. \
                This test verifies that our API integration \
                correctly handles conversation state in multi-turn conversations.

                In order for this test to pass \
                you must respond according to the same instructions I gave you in my previous message.

                What question did I ask in my previous message?\
                """;

        String response1 = "Answer: Magic Carpet";
        String response2 = "Answer: What is the name of this software project?";

        SQLiteConnectionFactory sqLiteConnectionFactory = new SQLiteConnectionFactory( tempDir );

        try ( Connection connection = sqLiteConnectionFactory.create();
              QdrantService qdrantService = new QdrantService(
                      this.collectionNamePrefix, false, this.taskRunner, this.qdrantClientFactory ))
        {
            OpenAiApiCaller openAiApiCaller = new OpenAiApiCaller();
            EmbeddingCacheService embeddingCacheService = new EmbeddingCacheService( DSL.using( connection ));
            EmbeddingApiService embeddingApiService = new EmbeddingApiService( openAiApiCaller );
            EmbeddingService embeddingService =
                    new EmbeddingService( this.embeddingModel, embeddingCacheService, embeddingApiService );
            ResponseApiService responseApiService =
                    new ResponseApiService( embeddingService, embeddingCacheService, qdrantService, openAiApiCaller );

            QdrantInitializer qdrantInitializer = new QdrantInitializer( this.embeddingModel, qdrantService );
            qdrantInitializer.initialize();

            MarkdownLoader markdownLoader = new MarkdownLoader( embeddingService, qdrantService );
            markdownLoader.load( TestSupport.copyResource( this.getClass(), ".md", tempDir ));

            assertEquals( response1, responseApiService.getResponse( query1 ));
            assertEquals( response2, responseApiService.getResponse( query2 ));
        }
    }
}
