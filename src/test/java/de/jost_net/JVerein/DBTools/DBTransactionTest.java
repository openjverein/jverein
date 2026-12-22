
package de.jost_net.JVerein.DBTools;

import static org.junit.jupiter.api.Assertions.*;

import java.rmi.RemoteException;
import java.sql.Timestamp;
import java.util.Date;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Mail;
import de.jost_net.JVerein.server.AbstractH2Test;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.datasource.rmi.ObjectNotFoundException;

@DisplayName("DBTransaction")
class DBTransactionTest extends AbstractH2Test
{
  @AfterEach
  void cleanup() throws Exception
  {
    for (int i = 0; i < 10; i++)
    {
      DBTransaction.rollback();
    }
    setTransactionObject(null);
  }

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
    DBTransaction.starten();

    Mail mail = erstelleMail("Commit");
    mail.store();

    DBTransaction.commit();

    Mail geladen = ladeMail(mail);

    assertNotNull(geladen);
    assertEquals("Commit", geladen.getBetreff());
  }

  @Test
  @DisplayName("Rollback entfernt neue Datensätze")
  void rollbackEntferntNeueDatensaetze() throws Exception
  {
    DBTransaction.starten();

    Mail mail = erstelleMail("Rollback");
    mail.store();

    DBTransaction.rollback();

    assertNull(ladeMail(mail));
  }

  @Test
  @DisplayName("Rollback nimmt Änderungen an bestehenden Datensätzen zurück")
  void rollbackNimmtAenderungenZurueck() throws Exception
  {
    Mail mail = erstelleMail("Original");
    mail.store();

    DBTransaction.starten();

    mail.setBetreff("Geändert");
    mail.store();

    DBTransaction.rollback();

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

    DBTransaction.starten();

    mail.setBetreff("Geändert");
    mail.store();

    DBTransaction.commit();

    Mail geladen = ladeMail(mail);

    assertNotNull(geladen);
    assertEquals("Geändert", geladen.getBetreff());
  }

  @Test
  @DisplayName("Mehrere Änderungen werden gemeinsam zurückgerollt")
  void rollbackMehrererAenderungen() throws Exception
  {
    DBTransaction.starten();

    Mail mail1 = erstelleMail("Mail 1");
    mail1.store();

    Mail mail2 = erstelleMail("Mail 2");
    mail2.store();

    DBTransaction.rollback();

    assertNull(ladeMail(mail1));
    assertNull(ladeMail(mail2));
  }

  @Test
  @DisplayName("Verschachteltes Starten erzeugt verschachtelte Transaktion")
  void verschachteltesStartenUndRollback() throws Exception
  {
    DBTransaction.starten();

    Mail mail1 = erstelleMail("Äußere Transaktion");
    mail1.store();

    DBTransaction.starten();

    Mail mail2 = erstelleMail("Innere Transaktion");
    mail2.store();

    DBTransaction.rollback();

    // Ein Rollback beendet zunächst nur eine Ebene.
    // Die äußere Transaktion bleibt offen.
    assertNotNull(ladeMail(mail1));
    assertNotNull(ladeMail(mail2));

    DBTransaction.rollback();

    assertNull(ladeMail(mail1));
    assertNull(ladeMail(mail2));
  }

  @Test
  @DisplayName("Commit einer Ebene und Rollback der anderen Ebene")
  void verschachteltesCommitUndRollback() throws Exception
  {
    DBTransaction.starten();

    Mail mail = erstelleMail("Commit und Rollback");
    mail.store();

    DBTransaction.starten();

    DBTransaction.commit();

    DBTransaction.rollback();

    assertNull(ladeMail(mail));
  }

  @Test
  @DisplayName("Rollback einer Ebene und Commit der anderen Ebene")
  void verschachteltesRollbackUndCommit() throws Exception
  {
    DBTransaction.starten();

    Mail mail = erstelleMail("Rollback und Commit");
    mail.store();

    DBTransaction.starten();

    DBTransaction.rollback();

    DBTransaction.commit();

    assertNotNull(ladeMail(mail));
  }

  @Test
  @DisplayName("Nach Rollback kann eine neue Transaktion gestartet werden")
  void neueTransaktionNachRollback() throws Exception
  {
    DBTransaction.starten();

    Mail mail1 = erstelleMail("Rollback");
    mail1.store();

    DBTransaction.rollback();

    DBTransaction.starten();

    Mail mail2 = erstelleMail("Commit");
    mail2.store();

    DBTransaction.commit();

    assertNull(ladeMail(mail1));
    assertNotNull(ladeMail(mail2));
  }

  @Test
  @DisplayName("Nach Commit kann eine neue Transaktion gestartet werden")
  void neueTransaktionNachCommit() throws Exception
  {
    DBTransaction.starten();

    Mail mail1 = erstelleMail("Commit 1");
    mail1.store();

    DBTransaction.commit();

    DBTransaction.starten();

    Mail mail2 = erstelleMail("Commit 2");
    mail2.store();

    DBTransaction.commit();

    assertNotNull(ladeMail(mail1));
    assertNotNull(ladeMail(mail2));
  }

  @Test
  @DisplayName("Commit ohne gestartete Transaktion ist unproblematisch")
  void commitOhneTransaktion()
  {
    assertDoesNotThrow(DBTransaction::commit);
  }

  @Test
  @DisplayName("Rollback ohne gestartete Transaktion ist unproblematisch")
  void rollbackOhneTransaktion()
  {
    assertDoesNotThrow(DBTransaction::rollback);
  }

  @Test
  @DisplayName("Mehrfacher Rollback ist unproblematisch")
  void mehrfacherRollback() throws Exception
  {
    DBTransaction.starten();

    Mail mail = erstelleMail("Mehrfacher Rollback");
    mail.store();

    DBTransaction.rollback();
    DBTransaction.rollback();

    assertNull(ladeMail(mail));
  }

  @Test
  @DisplayName("Auch bei fehlgeschlagenem Rollback werden Änderungen zurückgerollt")
  void fehlgeschlagenerRollbackNimmtAenderungenZurueck() throws Exception
  {
    DBTransaction.starten();

    Mail mail = erstelleMail("Rollback-Fehler");
    mail.store();

    DBObject transaction = getTransactionObject();
    DBObject spy = Mockito.spy(transaction);

    setTransactionObject(spy);

    Mockito.doAnswer(invocation -> {
      invocation.callRealMethod();
      throw new RemoteException("Rollback-Antwort fehlgeschlagen");
    }).when(spy).transactionRollback();

    // Der Fehler wird protokolliert, nicht weitergegeben.
    assertDoesNotThrow(DBTransaction::rollback);

    // Entscheidend: Die Änderung muss zurückgenommen worden sein.
    assertNull(ladeMail(mail));

    Mockito.verify(spy).transactionRollback();
  }

  @Test
  @DisplayName("Nach fehlgeschlagenem Rollback wird erneut zurückgerollt")
  void fehlgeschlagenerRollbackWirdErneutAusgefuehrt() throws Exception
  {
    DBTransaction.starten();

    Mail mail = erstelleMail("Fehlgeschlagener Rollback");
    mail.store();

    DBObject transaction = getTransactionObject();

    assertFalse(Mockito.mockingDetails(transaction).isMock());

    DBObject spy = Mockito.spy(transaction);

    setTransactionObject(spy);

    Mockito.doThrow(new RemoteException("Rollback fehlgeschlagen"))
        .doCallRealMethod().when(spy).transactionRollback();

    // Erster Versuch schlägt fehl.
    assertDoesNotThrow(DBTransaction::rollback);

    // Zweiter Versuch muss möglich sein.
    assertDoesNotThrow(DBTransaction::rollback);

    assertNull(ladeMail(mail));

    Mockito.verify(spy, Mockito.times(2)).transactionRollback();
  }

  private DBObject getTransactionObject() throws Exception
  {
    var field = DBTransaction.class.getDeclaredField("transactionObjekt");

    field.setAccessible(true);

    return (DBObject) field.get(null);
  }

  private void setTransactionObject(DBObject object) throws Exception
  {
    var field = DBTransaction.class.getDeclaredField("transactionObjekt");

    field.setAccessible(true);

    field.set(null, object);
  }
}
