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

package org.omegizent;

import org.omegizent.embedding.EmbeddingCacheService;
import org.omegizent.embedding.EmbeddingModel;
import org.omegizent.embedding.EmbeddingService;
import org.omegizent.embedding.SQLiteConnectionFactory;
import org.omegizent.ingest.markdown.MarkdownLoader;
import org.omegizent.openai.EmbeddingApiService;
import org.omegizent.openai.OpenAiApiCaller;
import org.omegizent.openai.ResponseApiService;
import org.omegizent.qdrant.QdrantInitializer;
import org.omegizent.qdrant.QdrantService;

import org.jooq.DSLContext;
import org.jooq.impl.DSL;

import java.nio.file.Paths;
import java.sql.Connection;

public class ApplicationContext implements AutoCloseable
{
    private final EmbeddingModel embeddingModel = EmbeddingModel.TEXT_EMBEDDING_3_LARGE;

    private ResponseApiService      responseApiService;
    private QdrantInitializer       qdrantInitializer;
    private MarkdownLoader          markdownLoader;
    private EmbeddingService        embeddingService;
    private EmbeddingCacheService   embeddingCacheService;
    private EmbeddingApiService     embeddingApiService;
    private QdrantService           qdrantService;
    private OpenAiApiCaller         openAiApiCaller;
    private DSLContext              dslContext;
    private Connection              connection;
    private SQLiteConnectionFactory sqliteConnectionFactory;

    private boolean closed = false;

    public ApplicationContext() {}

    /**
     * Allows the default configuration to be overridden, primarily to support testing.
     */
    ApplicationContext(
            QdrantInitializer     qdrantInitializer,
            MarkdownLoader        markdownLoader,
            EmbeddingService      embeddingService,
            EmbeddingCacheService embeddingCacheService,
            QdrantService         qdrantService,
            OpenAiApiCaller       openAiApiCaller,
            Connection            connection )
    {
        this.qdrantInitializer     = qdrantInitializer;
        this.markdownLoader        = markdownLoader;
        this.embeddingService      = embeddingService;
        this.embeddingCacheService = embeddingCacheService;
        this.qdrantService         = qdrantService;
        this.openAiApiCaller       = openAiApiCaller;
        this.connection            = connection;
    }

    public void close()
    {
        if ( this.closed ) return;
        this.closed = true;

        RuntimeException closeException = new RuntimeException( "Exception while closing application context." );

        try { if ( this.qdrantService != null ) this.qdrantService.close(); }
        catch ( Exception e ) { closeException.addSuppressed( e ); }

        try { if ( this.connection != null ) this.connection.close(); }
        catch ( Exception e ) { closeException.addSuppressed( e ); }

        if ( closeException.getSuppressed().length > 0 ) throw closeException;
    }

    public ResponseApiService getResponseApiService()
    {
        if ( this.closed ) throw new IllegalStateException( "Application context is closed." );

        if ( this.responseApiService == null )
        {
            this.getQdrantInitializer().initialize();
            this.getMarkdownLoader().load( Paths.get( "readme.md" ));

            this.responseApiService = new ResponseApiService(
                    this.getEmbeddingService(),
                    this.getEmbeddingCacheService(),
                    this.getQdrantService(),
                    this.getOpenAiApiCaller() );
        }

        return this.responseApiService;
    }

    private QdrantInitializer getQdrantInitializer()
    {
        if ( this.qdrantInitializer == null )
            this.qdrantInitializer = new QdrantInitializer( this.embeddingModel, this.getQdrantService() );
        return this.qdrantInitializer;
    }

    private MarkdownLoader getMarkdownLoader()
    {
        if ( this.markdownLoader == null )
            this.markdownLoader = new MarkdownLoader( this.getEmbeddingService(), this.getQdrantService() );
        return this.markdownLoader;
    }

    private EmbeddingService getEmbeddingService()
    {
        if ( this.embeddingService == null )
            this.embeddingService = new EmbeddingService(
                    this.embeddingModel, this.getEmbeddingCacheService(), this.getEmbeddingApiService() );
        return this.embeddingService;
    }

    private EmbeddingCacheService getEmbeddingCacheService()
    {
        if ( this.embeddingCacheService == null )
            this.embeddingCacheService = new EmbeddingCacheService( this.getDslContext() );
        return this.embeddingCacheService;
    }

    private EmbeddingApiService getEmbeddingApiService()
    {
        if ( this.embeddingApiService == null )
            this.embeddingApiService = new EmbeddingApiService( this.getOpenAiApiCaller() );
        return this.embeddingApiService;
    }

    private QdrantService getQdrantService()
    {
        if ( this.qdrantService == null ) this.qdrantService = new QdrantService();
        return this.qdrantService;
    }

    private OpenAiApiCaller getOpenAiApiCaller()
    {
        if ( this.openAiApiCaller == null ) this.openAiApiCaller = new OpenAiApiCaller();
        return this.openAiApiCaller;
    }

    private DSLContext getDslContext()
    {
        if ( this.dslContext == null ) this.dslContext = DSL.using( this.getConnection() );
        return this.dslContext;
    }

    private Connection getConnection()
    {
        if ( this.connection == null ) this.connection = this.getSQLiteConnectionFactory().create();
        return this.connection;
    }

    private SQLiteConnectionFactory getSQLiteConnectionFactory()
    {
        if ( this.sqliteConnectionFactory == null ) this.sqliteConnectionFactory = new SQLiteConnectionFactory();
        return this.sqliteConnectionFactory;
    }
}
