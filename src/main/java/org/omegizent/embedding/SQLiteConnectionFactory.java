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

import org.flywaydb.core.Flyway;
import org.sqlite.SQLiteDataSource;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class SQLiteConnectionFactory
{
    private final Path workDirectory;
    private final Path gitignoreFile;
    private final Path databaseFile;

    public SQLiteConnectionFactory()
    {
        this( Paths.get( "work" ));
    }

    public SQLiteConnectionFactory( Path workDirectory )
    {
        this.workDirectory = workDirectory;
        this.gitignoreFile = Paths.get( ".gitignore" );
        this.databaseFile  = Paths.get( "omegizent.db" );
    }

    public Connection create()
    {
        try { Files.createDirectories( this.workDirectory ); }
        catch ( IOException e ) { throw new RuntimeException( "Failed to create work directory.", e ); }

        try
        {
            Files.write(
                    this.workDirectory.resolve( this.gitignoreFile ),
                    List.of( "# created by Omegizent automatically", "*" ),
                    StandardOpenOption.CREATE_NEW );
        }
        catch ( FileAlreadyExistsException _ ) { /* preserve existing .gitignore file */ }
        catch ( IOException e ) { throw new RuntimeException( "Failed to create .gitignore for work directory.", e ); }

        Path databasePath = this.workDirectory.resolve( this.databaseFile );
        String databaseUrl = "jdbc:sqlite:" + databasePath;
        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl( databaseUrl );
        dataSource.setEnforceForeignKeys( true );

        Flyway.configure().dataSource( dataSource ).load().migrate();

        try { return dataSource.getConnection(); }
        catch ( SQLException e ) { throw new RuntimeException( "Failed to get database connection.", e ); }
    }
}
