
package de.jost_net.JVerein.DBTools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Mail;
import de.jost_net.JVerein.server.AbstractH2Test;
import de.willuhn.datasource.rmi.ObjectNotFoundException;

@DisplayName("DBTransaction")
class DBTransactionTest extends AbstractH2Test
{
  private Mail erstelleMail(String betreff) throws Exception
  {
    Mail mail = (Mail) Einstellungen.getDBService().createObject(Mail.class,
        null);

    mail.setBetreff(betreff);
    mail.setTxt("Transaktionstest");
    mail.setBearbeitung(new Timestamp(new Date().getTime()));

    return mail;
  }

  private Mail ladeMail(Mail mail) throws Exception
  {
    try
    {
      return (Mail) Einstellungen.getDBService().createObject(Mail.class,
          mail.getID());
    }
    catch (ObjectNotFoundException e)
    {
      return null;
    }
  }

  @Test
  @DisplayName("Commit speichert neue Datensätze")
  void commitSpeichertNeueDatensaetze() throws Exception
  {
    Mail mail = DBTransaction.call(() -> {
      Mail m = erstelleMail("Commit");
      m.store();
      return m;
    });

    Mail geladen = ladeMail(mail);

    assertNotNull(geladen);
    assertEquals("Commit", geladen.getBetreff());
  }

  @Test
  @DisplayName("Rollback entfernt neue Datensätze")
  void rollbackEntferntNeueDatensaetze() throws Exception
  {
    AtomicReference<Mail> reference = new AtomicReference<>();

    assertThrows(Exception.class, () -> {
      DBTransaction.run(() -> {
        Mail mail = erstelleMail("Rollback");
        mail.store();

        reference.set(mail);

        throw new Exception("Test-Rollback");
      });
    });

    assertNull(ladeMail(reference.get()));
  }

  @Test
  @DisplayName("Rollback nimmt Änderungen an bestehenden Datensätzen zurück")
  void rollbackNimmtAenderungenZurueck() throws Exception
  {
    Mail mail = erstelleMail("Original");
    mail.store();

    assertThrows(Exception.class, () -> {
      DBTransaction.run(() -> {
        mail.setBetreff("Geändert");
        mail.store();

        throw new Exception("Test-Rollback");
      });
    });

    Mail geladen = ladeMail(mail);

    assertNotNull(geladen);
    assertEquals("Original", geladen.getBetreff());
  }

  @Test
  @DisplayName("Commit speichert Änderungen an bestehenden Datensätzen")
  void commitSpeichertAenderungen() throws Exception
  {
    Mail mail = erstelleMail("Original");
    mail.store();

    DBTransaction.run(() -> {
      mail.setBetreff("Geändert");
      mail.store();
    });

    Mail geladen = ladeMail(mail);

    assertNotNull(geladen);
    assertEquals("Geändert", geladen.getBetreff());
  }

  @Test
  @DisplayName("Mehrere Änderungen werden gemeinsam zurückgerollt")
  void rollbackMehrererAenderungen() throws Exception
  {
    AtomicReference<Mail> mail1 = new AtomicReference<>();
    AtomicReference<Mail> mail2 = new AtomicReference<>();

    assertThrows(Exception.class, () -> {
      DBTransaction.run(() -> {
        Mail m1 = erstelleMail("Mail 1");
        m1.store();
        mail1.set(m1);

        Mail m2 = erstelleMail("Mail 2");
        m2.store();
        mail2.set(m2);

        throw new Exception("Test-Rollback");
      });
    });

    assertNull(ladeMail(mail1.get()));
    assertNull(ladeMail(mail2.get()));
  }

  @Test
  @DisplayName("Verschachtelte Aufrufe verwenden dieselbe Transaktion")
  void verschachtelteAufrufe() throws Exception
  {
    AtomicReference<Mail> mail = new AtomicReference<>();

    DBTransaction.run(() -> {
      Mail m = erstelleMail("Äußere Transaktion");
      m.store();
      mail.set(m);

      DBTransaction.run(() -> {
        Mail m2 = erstelleMail("Innere Transaktion");
        m2.store();
      });

      // Beide Datensätze gehören zur gleichen Transaktion.
    });

    assertNotNull(ladeMail(mail.get()));
  }

  @Test
  @DisplayName("Fehler in verschachteltem Aufruf führt zum Rollback")
  void verschachtelterFehlerFuehrtZuRollback() throws Exception
  {
    AtomicReference<Mail> mail = new AtomicReference<>();
    AtomicBoolean rollback = new AtomicBoolean(false);

    assertThrows(IllegalStateException.class, () -> {
      DBTransaction.run(() -> {
        DBTransaction.afterRollback(() -> rollback.set(true));

        Mail m = erstelleMail("Verschachtelter Fehler");
        m.store();
        mail.set(m);

        try
        {
          DBTransaction.run(() -> {
            throw new Exception("Fehler im inneren Aufruf");
          });
        }
        catch (Exception ignored)
        {
          // Fehler wird abgefangen.
          // Die Transaktion bleibt trotzdem rollbackOnly.
        }
      });
    });

    assertNull(ladeMail(mail.get()));
    assertTrue(rollback.get());
  }

  @Test
  @DisplayName("afterCommit wird nach erfolgreichem Commit ausgeführt")
  void afterCommitWirdAusgefuehrt() throws Exception
  {
    AtomicBoolean callback = new AtomicBoolean(false);

    DBTransaction.run(() -> {
      Mail mail = erstelleMail("AfterCommit");
      mail.store();

      DBTransaction.afterCommit(() -> callback.set(true));

      assertFalse(callback.get());
    });

    assertTrue(callback.get());
  }

  @Test
  @DisplayName("afterRollback wird nach erfolgreichem Rollback ausgeführt")
  void afterRollbackWirdAusgefuehrt() throws Exception
  {
    AtomicBoolean callback = new AtomicBoolean(false);

    assertThrows(Exception.class, () -> {
      DBTransaction.run(() -> {
        DBTransaction.afterRollback(() -> callback.set(true));

        Mail mail = erstelleMail("AfterRollback");
        mail.store();

        throw new Exception("Test-Rollback");
      });
    });

    assertTrue(callback.get());
  }

  @Test
  @DisplayName("afterCommit wird bei Rollback nicht ausgeführt")
  void afterCommitWirdBeiRollbackNichtAusgefuehrt() throws Exception
  {
    AtomicBoolean callback = new AtomicBoolean(false);

    assertThrows(Exception.class, () -> {
      DBTransaction.run(() -> {
        DBTransaction.afterCommit(() -> callback.set(true));

        throw new Exception("Test-Rollback");
      });
    });

    assertFalse(callback.get());
  }

  @Test
  @DisplayName("afterRollback wird bei Commit nicht ausgeführt")
  void afterRollbackWirdBeiCommitNichtAusgefuehrt() throws Exception
  {
    AtomicBoolean callback = new AtomicBoolean(false);

    DBTransaction.run(() -> {
      DBTransaction.afterRollback(() -> callback.set(true));
    });

    assertFalse(callback.get());
  }

  @Test
  @DisplayName("Mehrere Callbacks werden in Registrierungsreihenfolge ausgeführt")
  void mehrereCallbacksWerdenAusgefuehrt() throws Exception
  {
    StringBuilder result = new StringBuilder();

    DBTransaction.run(() -> {
      DBTransaction.afterCommit(() -> result.append("A"));
      DBTransaction.afterCommit(() -> result.append("B"));
      DBTransaction.afterCommit(() -> result.append("C"));
    });

    assertEquals("ABC", result.toString());
  }

  @Test
  @DisplayName("Fehler in einem Callback verhindert weitere Callbacks nicht")
  void callbackFehlerVerhindertWeitereCallbacksNicht() throws Exception
  {
    AtomicBoolean callback = new AtomicBoolean(false);

    DBTransaction.run(() -> {
      DBTransaction.afterCommit(() -> {
        throw new RuntimeException("Callback-Fehler");
      });

      DBTransaction.afterCommit(() -> callback.set(true));
    });

    assertTrue(callback.get());
  }

  @Test
  @DisplayName("Callback kann eine neue Transaktion starten")
  void callbackKannNeueTransaktionStarten() throws Exception
  {
    AtomicReference<Mail> mail = new AtomicReference<>();

    DBTransaction.run(() -> {
      DBTransaction.afterCommit(() -> {
        try
        {
          DBTransaction.run(() -> {
            Mail m = erstelleMail("Neue Transaktion");
            m.store();
            mail.set(m);
          });
        }
        catch (Exception ex)
        {
          throw new RuntimeException(ex);
        }
      });
    });

    assertNotNull(mail.get());
    assertNotNull(ladeMail(mail.get()));
  }

  @Test
  @DisplayName("Transaktion kann nach Commit erneut gestartet werden")
  void neueTransaktionNachCommit() throws Exception
  {
    Mail mail1 = DBTransaction.call(() -> {
      Mail m = erstelleMail("Commit 1");
      m.store();
      return m;
    });

    Mail mail2 = DBTransaction.call(() -> {
      Mail m = erstelleMail("Commit 2");
      m.store();
      return m;
    });

    assertNotNull(ladeMail(mail1));
    assertNotNull(ladeMail(mail2));
  }

  @Test
  @DisplayName("Transaktion kann nach Rollback erneut gestartet werden")
  void neueTransaktionNachRollback() throws Exception
  {
    AtomicReference<Mail> mail1 = new AtomicReference<>();

    assertThrows(Exception.class, () -> {
      DBTransaction.run(() -> {
        Mail m = erstelleMail("Rollback");
        m.store();
        mail1.set(m);

        throw new Exception("Test-Rollback");
      });
    });

    Mail mail2 = DBTransaction.call(() -> {
      Mail m = erstelleMail("Commit");
      m.store();
      return m;
    });

    assertNull(ladeMail(mail1.get()));
    assertNotNull(ladeMail(mail2));
  }

  @Test
  @DisplayName("runInContext übernimmt den Transaktionskontext")
  void runInContextUebernimmtTransaktionskontext() throws Exception
  {
    AtomicReference<DBTransaction> current = new AtomicReference<>();
    AtomicReference<Throwable> error = new AtomicReference<>();

    DBTransaction.run(() -> {

      DBTransaction transaction = DBTransaction.getCurrentTransaction();

      Thread worker = new Thread(() -> {
        try
        {
          transaction.runInContext(() -> {
            current.set(DBTransaction.getCurrentTransaction());
          });
        }
        catch (Throwable ex)
        {
          error.set(ex);
        }
      });

      worker.start();
      worker.join();

      if (error.get() != null)
        throw new RuntimeException(error.get());

      assertSame(transaction, current.get());
    });
  }
}
