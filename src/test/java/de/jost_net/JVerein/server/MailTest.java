
package de.jost_net.JVerein.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Mail;
import de.jost_net.JVerein.rmi.MailAnhang;
import de.jost_net.JVerein.rmi.MailEmpfaenger;

@DisplayName("Mail")
class MailTest extends AbstractH2Test
{
  private Mail erstelleMail() throws Exception
  {
    Mail mail = (Mail) Einstellungen.getDBService().createObject(Mail.class,
        null);
    mail.setBetreff("Test");
    mail.setTxt("Test");
    mail.setBearbeitung(new Timestamp(new Date().getTime()));
    return mail;
  }

  @Test
  @DisplayName("Empfängerliste kann gesetzt werden")
  void empfaengerlisteKannGesetztWerden() throws Exception
  {
    Mail mail = erstelleMail();
    List<MailEmpfaenger> empfaenger = new ArrayList<>();

    mail.setEmpfaenger(empfaenger);

    assertSame(empfaenger, mail.getEmpfaenger(true));
  }

  @Test
  @DisplayName("Anhangliste kann gesetzt werden")
  void anhanglisteKannGesetztWerden() throws Exception
  {
    Mail mail = erstelleMail();
    List<MailAnhang> anhaenge = new ArrayList<>();

    mail.setAnhang(anhaenge);

    assertSame(anhaenge, mail.getAnhang(true));
  }

  @Test
  @DisplayName("Entfernen und Hinzufügen von Empfängern bei einer Duplikation")
  void duplizierteMailKannEmpfaengerAendern() throws Exception
  {
    Mail original = erstelleMail();

    MailEmpfaenger alt = erstelleEmpfaenger();
    original.setEmpfaenger(new ArrayList<>(List.of(alt)));

    Mail kopie = erstelleMail();

    List<MailEmpfaenger> empfaenger = new ArrayList<>();
    for (MailEmpfaenger master : original.getEmpfaenger())
    {
      MailEmpfaenger me = (MailEmpfaenger) Einstellungen.getDBService()
          .createObject(MailEmpfaenger.class, null);

      me.setMitglied(master.getMitglied());
      me.setEmail(master.getEmail());
      empfaenger.add(me);
    }
    kopie.setEmpfaenger(empfaenger);

    // Alten Empfänger entfernen
    kopie.getEmpfaenger().clear();

    // Neuen Empfänger hinzufügen
    MailEmpfaenger neu = erstelleEmpfaenger();
    kopie.getEmpfaenger().add(neu);

    assertEquals(1, kopie.getEmpfaenger().size());
    assertSame(neu, kopie.getEmpfaenger().get(0));
    assertNotSame(alt, kopie.getEmpfaenger().get(0));
  }

  @Test
  @DisplayName("Entfernen und Hinzufügen von Anhängen bei einer Duplikation")
  void duplizierteMailKannAnhaengeAendern() throws Exception
  {
    Mail original = erstelleMail();

    MailAnhang alt = erstelleAnhang();
    original.setAnhang(new ArrayList<>(List.of(alt)));

    Mail kopie = erstelleMail();

    List<MailAnhang> anhaenge = new ArrayList<>();
    for (MailAnhang master : original.getAnhang())
    {
      MailAnhang ma = (MailAnhang) Einstellungen.getDBService()
          .createObject(MailAnhang.class, null);

      ma.setAnhang(master.getAnhang());
      ma.setDateiname(master.getDateiname());
      anhaenge.add(ma);
    }
    kopie.setAnhang(anhaenge);

    // Alten Anhang entfernen
    kopie.getAnhang().clear();

    // Neuen Anhang hinzufügen
    MailAnhang neu = erstelleAnhang();
    kopie.getAnhang().add(neu);

    assertEquals(1, kopie.getAnhang().size());
    assertSame(neu, kopie.getAnhang().get(0));
    assertNotSame(alt, kopie.getAnhang().get(0));
  }

  @Test
  @DisplayName("Empfänger werden beim ersten Abruf aus der DB geladen und zwischengespeichert")
  void empfaengerWerdenZwischengespeichert() throws Exception
  {
    Mail mail = erstelleMail();

    MailEmpfaenger empfaenger = erstelleEmpfaenger();
    empfaenger.setEmail("alt@example.org");

    mail.setEmpfaenger(new ArrayList<>(List.of(empfaenger)));
    mail.store();

    // Empfänger separat speichern
    empfaenger.setMail(mail);
    empfaenger.store();

    // Cache explizit leeren, damit aus der DB geladen wird.
    mail.setEmpfaenger(null);

    List<MailEmpfaenger> ersterAbruf = mail.getEmpfaenger();
    List<MailEmpfaenger> zweiterAbruf = mail.getEmpfaenger();

    assertSame(ersterAbruf, zweiterAbruf);
    assertEquals(1, ersterAbruf.size());
    assertEquals("alt@example.org", ersterAbruf.get(0).getEmail());
  }

  @Test
  @DisplayName("Änderungen an zwischengespeicherten Empfängern bleiben erhalten")
  void aenderungenAnZwischengespeichertenEmpfaengernBleibenErhalten()
      throws Exception
  {
    Mail mail = erstelleMail();

    MailEmpfaenger alt = erstelleEmpfaenger();
    alt.setEmail("alt@example.org");

    mail.setEmpfaenger(new ArrayList<>(List.of(alt)));
    mail.store();

    // Empfänger aus der DB laden und damit den Cache befüllen.
    mail.setEmpfaenger(null);
    List<MailEmpfaenger> empfaenger = mail.getEmpfaenger();

    // Alten Empfänger entfernen.
    empfaenger.clear();

    // Neuen Empfänger hinzufügen.
    MailEmpfaenger neu = erstelleEmpfaenger();
    neu.setEmail("neu@example.org");
    empfaenger.add(neu);

    // Cache muss weiterhin die Änderungen enthalten.
    assertSame(empfaenger, mail.getEmpfaenger());
    assertEquals(1, mail.getEmpfaenger().size());
    assertEquals("neu@example.org", mail.getEmpfaenger().get(0).getEmail());
  }

  @Test
  @DisplayName("Erzwungenes Neuladen berücksichtigt gespeicherte Änderungen")
  void erzwungenesNeuladenBeruecksichtigtGespeicherteAenderungen()
      throws Exception
  {
    Mail mail = erstelleMail();

    MailEmpfaenger alt = erstelleEmpfaenger();
    alt.setEmail("alt@example.org");

    mail.setEmpfaenger(new ArrayList<>(List.of(alt)));
    mail.store();

    // Cache leeren und Datenbank laden.
    mail.setEmpfaenger(null);
    List<MailEmpfaenger> empfaenger = mail.getEmpfaenger();

    // Änderung durchführen.
    empfaenger.clear();

    MailEmpfaenger neu = erstelleEmpfaenger();
    neu.setEmail("neu@example.org");
    empfaenger.add(neu);

    // Änderung über die Datenbank speichern.
    neu.setMail(mail);
    neu.store();
    alt.delete();

    // Cache bewusst neu laden.
    List<MailEmpfaenger> neuGeladen = mail.getEmpfaenger(true);

    assertEquals(1, neuGeladen.size());
    assertEquals("neu@example.org", neuGeladen.get(0).getEmail());
  }

  private MailEmpfaenger erstelleEmpfaenger() throws Exception
  {
    return (MailEmpfaenger) Einstellungen.getDBService()
        .createObject(MailEmpfaenger.class, null);
  }

  private MailAnhang erstelleAnhang() throws Exception
  {
    return (MailAnhang) Einstellungen.getDBService()
        .createObject(MailAnhang.class, null);
  }

}
