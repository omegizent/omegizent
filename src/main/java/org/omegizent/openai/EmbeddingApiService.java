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

import org.omegizent.ConsoleLogger;
import org.omegizent.embedding.EmbeddingModel;
import org.omegizent.embedding.ImmutableDoubleArray;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class EmbeddingApiService
{
    private final String          taskName;
    private final String          apiEndpoint;
    private final int             inputLimit;
    private final boolean         logApiSummary;
    private final boolean         logApiRequest;
    private final boolean         logApiResponseHeaders;
    private final boolean         logApiResponse;
    private final List< Pattern > embeddedJsonPatterns;
    private final OpenAiApiCaller openAiApiCaller;
    private final ConsoleLogger   consoleLogger;

    public EmbeddingApiService( OpenAiApiCaller openAiApiCaller )
    {
        boolean logApiSummary         = false;
        boolean logApiRequest         = false;
        boolean logApiResponseHeaders = false;
        boolean logApiResponse        = false;

        this(
                logApiSummary,
                logApiRequest,
                logApiResponseHeaders,
                logApiResponse,
                openAiApiCaller,
                new ConsoleLogger() );
    }

    /**
     * Allows the default configuration to be overridden, primarily to support testing.
     */
    EmbeddingApiService(
            boolean logApiSummary,
            boolean logApiRequest,
            boolean logApiResponseHeaders,
            boolean logApiResponse,
            OpenAiApiCaller openAiApiCaller,
            ConsoleLogger consoleLogger )
    {
        if ( openAiApiCaller == null ) throw new IllegalArgumentException( "OpenAI API caller must not be null." );
        if ( consoleLogger == null ) throw new IllegalArgumentException( "Console logger must not be null." );

        this.taskName              = "Embedding API Call";
        this.apiEndpoint           = "https://api.openai.com/v1/embeddings";
        this.inputLimit            = 20_000;
        this.logApiSummary         = logApiSummary;
        this.logApiRequest         = logApiRequest;
        this.logApiResponseHeaders = logApiResponseHeaders;
        this.logApiResponse        = logApiResponse;
        this.embeddedJsonPatterns  = List.of();
        this.openAiApiCaller       = openAiApiCaller;
        this.consoleLogger         = consoleLogger;
    }

    public ImmutableDoubleArray getEmbeddingVector( EmbeddingModel embeddingModel, String input )
    {
        if ( embeddingModel == null ) throw new IllegalArgumentException( "Embedding model must not be null." );
        if ( input == null ) throw new IllegalArgumentException( "Input must not be null." );
        if ( input.isEmpty() ) throw new IllegalArgumentException( "Input must not be empty." );

        if ( input.length() > this.inputLimit )
        {
            String message = String.format(
                    "Input length must not be greater than %,d. Actual Length: %,d", this.inputLimit, input.length() );
            throw new IllegalArgumentException( message );
        }

        String startMessage = String.format( "Input Length: %,d", input.length() );

        ObjectMapper objectMapper = new ObjectMapper();
        ObjectNode requestNode = objectMapper.createObjectNode();
        requestNode.put( "model", embeddingModel.getName() );
        requestNode.put( "input", input );

        Map< String, Integer > arraysToTrim = Map.of();

        JsonNode responseNode = this.openAiApiCaller.getResponse(
                this.taskName,
                this.apiEndpoint,
                requestNode,
                startMessage,
                this.logApiSummary,
                this.logApiRequest,
                this.logApiResponseHeaders,
                this.logApiResponse,
                this.embeddedJsonPatterns,
                arraysToTrim );

        if ( this.logApiSummary )
        {
            int totalTokens = responseNode.path( "usage" ).path( "total_tokens" ).intValue();
            this.consoleLogger.println( String.format( "%s, Tokens: %,d", this.taskName, totalTokens ));
        }

        JsonNode embeddingNode = responseNode.path( "data" ).get( 0 ).path( "embedding" );
        double[] vector = embeddingNode.valueStream().mapToDouble( JsonNode::asDouble ).toArray();
        return new ImmutableDoubleArray( vector );
    }
}
