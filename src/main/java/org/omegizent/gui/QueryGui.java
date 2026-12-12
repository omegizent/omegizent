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

package org.omegizent.gui;

import org.omegizent.ApplicationContext;
import org.omegizent.openai.ResponseApiService;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Background;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.util.concurrent.CompletableFuture;

public class QueryGui extends Application
{
    private VBox conversationBox;
    private ScrollPane scrollPane;
    private TextArea inputArea;
    private Button sendButton;

    private ApplicationContext applicationContext;
    private ResponseApiService responseApiService;

    public void init()
    {
        try
        {
            this.applicationContext = new ApplicationContext();
            this.responseApiService = this.applicationContext.getResponseApiService();
        }
        catch ( Exception initException )
        {
            RuntimeException exception =
                    new RuntimeException( "Exception while initializing application.", initException );

            try { this.stop(); }
            catch ( Exception stopException ) { exception.addSuppressed( stopException ); }

            throw exception;
        }
    }

    public void stop()
    {
        if ( this.applicationContext == null ) return;
        this.applicationContext.close();
    }

    public void start( Stage stage )
    {
        this.conversationBox = new VBox();

        this.scrollPane = new ScrollPane( this.conversationBox );
        this.scrollPane.setFitToWidth( true );

        this.inputArea = new TextArea();
        this.inputArea.setWrapText( true );

        this.sendButton = new Button( "Send" );

        HBox inputRow = new HBox( this.inputArea, this.sendButton );
        HBox.setHgrow( this.inputArea, Priority.ALWAYS );

        BorderPane root = new BorderPane();
        root.setCenter( this.scrollPane );
        root.setBottom( inputRow );

        this.conversationBox.heightProperty().addListener( _ -> this.scrollPane.setVvalue( 1.0 ));
        this.sendButton.setOnAction( _ -> this.sendUserMessage() );

        this.addApiMessage( "Welcome to Omegizent. How can I help?" );

        Scene scene = new Scene( root, 800, 600 );

        stage.setTitle( "Omegizent" );
        stage.setScene( scene );
        stage.show();
    }

    private void addUsrMessage( String text )
    {
        Label label = new Label( text );
        label.setWrapText( true );
        label.setBackground( Background.fill( Color.LIGHTGRAY ));
        this.conversationBox.getChildren().add( label );
    }

    private void addApiMessage( String text )
    {
        Label label = new Label( text );
        label.setWrapText( true );
        this.conversationBox.getChildren().add( label );
    }

    private void sendUserMessage()
    {
        String text = this.inputArea.getText().trim();
        this.inputArea.clear();
        if ( text.isEmpty() ) return;

        this.inputArea.setDisable( true );
        this.sendButton.setDisable( true );
        this.addUsrMessage( text );

        CompletableFuture
                .supplyAsync( () -> this.responseApiService.getResponse( text ))
                .thenAccept( response -> Platform.runLater( () -> this.processApiResponse( response )))
                .exceptionally( e -> { System.out.println( "Exception Occurred: " + e ); return null; } );
    }

    private void processApiResponse( String response )
    {
        this.inputArea.setDisable( false );
        this.sendButton.setDisable( false );
        this.addApiMessage( response );
        this.inputArea.requestFocus();
    }
}
