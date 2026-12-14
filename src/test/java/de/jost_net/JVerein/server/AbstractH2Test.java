package de.jost_net.JVerein.server;

import java.nio.file.Files;
import java.nio.file.Path;
import java.rmi.RemoteException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.willuhn.logging.Logger;

/**
 * Basisklasse für alle H2-Integrations Tests. Die Test-DB wird einmalig aus den
 * Updatescripts erstellt. Vor jedem Test wird sie auf den Ausgangszustand
 * zurückgesetzt.
 */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("JVerein-H2-DB")
public abstract class AbstractH2Test extends AbstractJVereinTest
{
  private static MockedStatic<Einstellungen> einstellungen;

  private static Path sqlFile;

  private static TestJVereinDBService db;

  @BeforeAll
  static synchronized void init() throws Exception
  {
    System.setProperty(TestJVereinDBService.class.getName() + ".uppercase",
        "true");

    if (db == null)
    {
      db = new TestJVereinDBService();
      db.start();
      db.checkConsistency();

      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
        try
        {
          db.stop(true);
        }
        catch (Exception e)
        {
          Logger.error("Fehler beim Stoppen der H2-Test-DB", e);
        }
      }, "H2-Testdatenbank-Shutdown"));
    }
    einstellungen = Mockito.mockStatic(Einstellungen.class,
        Mockito.CALLS_REAL_METHODS);

    einstellungen.when(Einstellungen::getDBService).thenReturn(db);

    if (sqlFile == null)
    {
      sqlFile = Files.createTempFile("h2-test-db", ".sql");
      sqlFile.toFile().deleteOnExit();

      // Legacy Mode ist nötig, damit die AutoIncrement Spalten richtig gesetzt
      // werden.
      db.executeUpdate("SET MODE LEGACY", null);

      db.execute("SCRIPT TO '"
          + sqlFile.toAbsolutePath().toString().replace("'", "''") + "'", null,
          rs -> null);
    }
  }

  @BeforeEach
  void cleanDatabase() throws RemoteException
  {
    db.executeUpdate("DROP ALL OBJECTS", null);
    db.executeUpdate(
        "RUNSCRIPT FROM '"
            + sqlFile.toAbsolutePath().toString().replace("'", "''") + "'",
        null);
  }

  @AfterAll
  static void cleanUp()
  {
    if (einstellungen != null)
    {
      einstellungen.close();
    }
  }
}
