package de.jost_net.JVerein.DBTools;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Timestamp;
import java.util.Date;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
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
  private static final long TIMEOUT = 5;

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

  // ------------------------------------------------------------
  // Commit und Rollback
  // ------------------------------------------------------------

  @Test
  @DisplayName("Commit speichert neue Datensätze")
  void commitSpeichertNeueDatensaetze() throws Exception
  {
    Mail mail = DBTransaction.call(() -> {
      Mail m = erstelleMail("Commit");
      m.store();
      return m;
    });

    assertNotNull(ladeMail(mail));
    assertEquals("Commit", ladeMail(mail).getBetreff());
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

    assertEquals("Original", ladeMail(mail).getBetreff());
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

    assertEquals("Geändert", ladeMail(mail).getBetreff());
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
  }// ------------------------------------------------------------
   // Verschachtelte Transaktionen
   // ------------------------------------------------------------

  @Test
  @DisplayName("Verschachtelte Aufrufe verwenden dieselbe Transaktion")
  void verschachtelteAufrufe() throws Exception
  {
    AtomicReference<Mail> mail1 = new AtomicReference<>();
    AtomicReference<Mail> mail2 = new AtomicReference<>();
    AtomicReference<DBTransaction> transaction = new AtomicReference<>();

    DBTransaction.run(() -> {
      transaction.set(DBTransaction.getCurrentTransaction());

      Mail m1 = erstelleMail("Äußere Transaktion");
      m1.store();
      mail1.set(m1);

      DBTransaction.run(() -> {
        assertSame(transaction.get(), DBTransaction.getCurrentTransaction());

        Mail m2 = erstelleMail("Innere Transaktion");
        m2.store();
        mail2.set(m2);
      });

      assertSame(transaction.get(), DBTransaction.getCurrentTransaction());
    });

    assertNotNull(ladeMail(mail1.get()));
    assertNotNull(ladeMail(mail2.get()));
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
          // Die Transaktion bleibt rollbackOnly.
        }
      });
    });

    assertNull(ladeMail(mail.get()));
    assertTrue(rollback.get());
  }

  // ------------------------------------------------------------
  // Callbacks
  // ------------------------------------------------------------

  @Test
  @DisplayName("afterCommit wird nach erfolgreichem Commit ausgeführt")
  void afterCommitWirdAusgefuehrt() throws Exception
  {
    AtomicBoolean callback = new AtomicBoolean(false);

    DBTransaction.run(() -> {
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

    DBTransaction
        .run(() -> DBTransaction.afterRollback(() -> callback.set(true)));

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
  @DisplayName("Callback wird genau einmal ausgeführt")
  void callbackWirdGenauEinmalAusgefuehrt() throws Exception
  {
    AtomicInteger counter = new AtomicInteger();

    DBTransaction
        .run(() -> DBTransaction.afterCommit(counter::incrementAndGet));

    assertEquals(1, counter.get());
  }

  @Test
  @DisplayName("afterCommit ohne Transaktion wird abgelehnt")
  void afterCommitOhneTransaktion()
  {
    assertThrows(IllegalStateException.class,
        () -> DBTransaction.afterCommit(() -> {
        }));
  }

  @Test
  @DisplayName("afterRollback ohne Transaktion wird abgelehnt")
  void afterRollbackOhneTransaktion()
  {
    assertThrows(IllegalStateException.class,
        () -> DBTransaction.afterRollback(() -> {
        }));
  }

  // ------------------------------------------------------------
  // API und Lebenszyklus
  // ------------------------------------------------------------

  @Test
  @DisplayName("call gibt Ergebnis korrekt zurück")
  void callGibtErgebnisZurueck() throws Exception
  {
    String result = DBTransaction.call(() -> "Ergebnis");

    assertEquals("Ergebnis", result);
  }

  @Test
  @DisplayName("Neue Transaktion nach Commit möglich")
  void neueTransaktionNachCommit() throws Exception
  {
    DBTransaction.run(() -> {
      assertNotNull(DBTransaction.getCurrentTransaction());
    });

    assertNull(DBTransaction.getCurrentTransaction());

    assertDoesNotThrow(() -> DBTransaction
        .run(() -> assertNotNull(DBTransaction.getCurrentTransaction())));
  }

  @Test
  @DisplayName("Neue Transaktion nach Rollback möglich")
  void neueTransaktionNachRollback() throws Exception
  {
    assertThrows(Exception.class, () -> DBTransaction.run(() -> {
      throw new Exception("Test-Rollback");
    }));

    assertNull(DBTransaction.getCurrentTransaction());

    assertDoesNotThrow(() -> DBTransaction
        .run(() -> assertNotNull(DBTransaction.getCurrentTransaction())));
  }

  @Test
  @DisplayName("Abgeschlossene Transaktion kann nicht erneut verwendet werden")
  void runInContextNachCommitWirdAbgelehnt() throws Exception
  {
    AtomicReference<DBTransaction> reference = new AtomicReference<>();

    DBTransaction
        .run(() -> reference.set(DBTransaction.getCurrentTransaction()));

    assertThrows(IllegalStateException.class,
        () -> reference.get().runInContext(() -> fail(
            "Abgeschlossene Transaktion darf nicht verwendet werden")));
  } // ------------------------------------------------------------
  // runInContext und ThreadLocal
  // ------------------------------------------------------------

  @Test
  @DisplayName("runInContext übernimmt Transaktion und stellt ThreadLocal wieder her")
  void runInContextUebernimmtTransaktion() throws Exception
  {
    AtomicReference<DBTransaction> result = new AtomicReference<>();
    AtomicReference<DBTransaction> after = new AtomicReference<>();
    AtomicReference<Throwable> error = new AtomicReference<>();

    DBTransaction.run(() -> {
      DBTransaction transaction = DBTransaction.getCurrentTransaction();

      Thread worker = new Thread(() -> {
        try
        {
          transaction.runInContext(() -> {
            result.set(DBTransaction.getCurrentTransaction());
          });

          after.set(DBTransaction.getCurrentTransaction());
        }
        catch (Throwable ex)
        {
          error.set(ex);
        }
      });

      worker.start();
      worker.join(TimeUnit.SECONDS.toMillis(TIMEOUT));

      assertFalse(worker.isAlive(), "Worker-Thread hängt");
      assertNull(error.get());
      assertSame(transaction, result.get());
      assertNull(after.get());

      assertSame(transaction, DBTransaction.getCurrentTransaction());
    });
  }

  @Test
  @DisplayName("Exception in runInContext führt zum Rollback")
  void runInContextFehlerFuehrtZuRollback() throws Exception
  {
    AtomicReference<Mail> reference = new AtomicReference<>();

    assertThrows(IllegalStateException.class, () -> {
      DBTransaction.run(() -> {
        DBTransaction transaction = DBTransaction.getCurrentTransaction();

        Mail mail = erstelleMail("Worker-Fehler");
        mail.store();
        reference.set(mail);

        AtomicReference<Throwable> error = new AtomicReference<>();

        Thread worker = new Thread(() -> {
          try
          {
            transaction.runInContext(() -> {
              throw new Exception("Worker-Fehler");
            });
          }
          catch (Throwable ex)
          {
            error.set(ex);
          }
        });

        worker.start();
        worker.join(TimeUnit.SECONDS.toMillis(TIMEOUT));

        assertFalse(worker.isAlive(), "Worker-Thread hängt");
        assertInstanceOf(Exception.class, error.get());
      });
    });

    assertNull(ladeMail(reference.get()));
  }

  // ------------------------------------------------------------
  // Nebenläufigkeit
  // ------------------------------------------------------------

  @Test
  @DisplayName("Parallele eigenständige Transaktion wird abgewiesen")
  void paralleleTransaktionWirdAbgewiesen() throws Exception
  {
    AtomicReference<Throwable> error = new AtomicReference<>();

    DBTransaction.run(() -> {
      Thread worker = new Thread(() -> {
        try
        {
          DBTransaction.run(
              () -> fail("Zweite Transaktion hätte abgewiesen werden müssen"));
        }
        catch (Throwable ex)
        {
          error.set(ex);
        }
      });

      worker.start();
      worker.join(TimeUnit.SECONDS.toMillis(TIMEOUT));

      assertFalse(worker.isAlive(), "Worker-Thread hängt");
    });

    assertInstanceOf(IllegalStateException.class, error.get());
  }

  @Test
  @DisplayName("Zwei Worker verwenden dieselbe Transaktion nacheinander")
  void zweiWorkerVerwendenDieselbeTransaktion() throws Exception
  {
    ExecutorService executor = Executors.newFixedThreadPool(2);

    CountDownLatch firstEntered = new CountDownLatch(1);
    CountDownLatch releaseFirst = new CountDownLatch(1);
    CountDownLatch secondEntered = new CountDownLatch(1);

    try
    {
      DBTransaction.run(() -> {
        DBTransaction transaction = DBTransaction.getCurrentTransaction();

        Future<?> first = executor.submit(() -> {
          try
          {
            transaction.runInContext(() -> {
              firstEntered.countDown();

              if (!releaseFirst.await(TIMEOUT, TimeUnit.SECONDS))
                throw new IllegalStateException("Timeout Worker 1");
            });
          }
          catch (Exception e)
          {
            throw new RuntimeException(e);
          }
        });

        assertTrue(firstEntered.await(TIMEOUT, TimeUnit.SECONDS));

        Future<?> second = executor.submit(() -> {
          try
          {
            transaction.runInContext(secondEntered::countDown);
          }
          catch (Exception e)
          {
            throw new RuntimeException(e);
          }
        });

        assertFalse(secondEntered.await(200, TimeUnit.MILLISECONDS));

        releaseFirst.countDown();

        first.get(TIMEOUT, TimeUnit.SECONDS);
        second.get(TIMEOUT, TimeUnit.SECONDS);

        assertEquals(0, secondEntered.getCount());
      });
    }
    finally
    {
      releaseFirst.countDown();
      executor.shutdownNow();
      assertTrue(executor.awaitTermination(TIMEOUT, TimeUnit.SECONDS));
    }
  }

  @Test
  @DisplayName("Commit wartet auf laufenden runInContext")
  void commitWartetAufRunInContext() throws Exception
  {
    ExecutorService executor = Executors.newFixedThreadPool(2);

    CountDownLatch workerEntered = new CountDownLatch(1);
    CountDownLatch releaseWorker = new CountDownLatch(1);
    CountDownLatch commitCallback = new CountDownLatch(1);

    try
    {
      Future<?> outer = executor.submit(() -> {
        try
        {
          DBTransaction.run(() -> {
            DBTransaction transaction = DBTransaction.getCurrentTransaction();

            DBTransaction.afterCommit(commitCallback::countDown);

            Future<?> worker = executor.submit(() -> {
              try
              {
                transaction.runInContext(() -> {
                  workerEntered.countDown();

                  if (!releaseWorker.await(TIMEOUT, TimeUnit.SECONDS))
                    throw new IllegalStateException("Timeout Worker");
                });
              }
              catch (Exception e)
              {
                throw new RuntimeException(e);
              }
            });

            if (!workerEntered.await(TIMEOUT, TimeUnit.SECONDS))
              throw new IllegalStateException("Worker nicht gestartet");

            releaseWorker.countDown();

            worker.get(TIMEOUT, TimeUnit.SECONDS);
          });
        }
        catch (Exception e)
        {
          throw new RuntimeException(e);
        }
      });

      outer.get(TIMEOUT, TimeUnit.SECONDS);

      assertEquals(0, commitCallback.getCount());
    }
    finally
    {
      releaseWorker.countDown();
      executor.shutdownNow();

      assertTrue(executor.awaitTermination(TIMEOUT, TimeUnit.SECONDS));
    }
  }
}
