
package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.rmi.RemoteException;
import java.util.TreeSet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.rmi.MailAnhang;
import de.jost_net.JVerein.server.AbstractJVereinTest;
import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

class MailSenderTest extends AbstractJVereinTest
{
  private MailSender mailSender;

  @BeforeEach
  void vorbereiten()
  {
    mailSender = new MailSender("localhost", "25", null, null,
        "absender@test.de", "Test Absender", null, null, false, false, 0, null);
  }

  private MimeMessage versendeUndLiefereMail(String[] empfaenger,
      String betreff, String text, TreeSet<MailAnhang> anhaenge)
      throws Exception
  {
    try (
        MockedStatic<Transport> transport = Mockito.mockStatic(Transport.class))
    {
      mailSender.sendMail(empfaenger, betreff, text, anhaenge);

      ArgumentCaptor<MimeMessage> captor = ArgumentCaptor
          .forClass(MimeMessage.class);

      transport
          .verify(() -> Transport.send(captor.capture(), isNull(), isNull()));

      return captor.getValue();
    }
  }

  @Test
  void mailWirdKorrektVersendet() throws Exception
  {
    MimeMessage mail = versendeUndLiefereMail(
        new String[] { "empfaenger@test.de" }, "Testbetreff", "Testnachricht",
        new TreeSet<>());

    Multipart multipart = (Multipart) mail.getContent();

    assertEquals(1, multipart.getCount());

    assertEquals("Testnachricht",
        multipart.getBodyPart(0).getContent().toString().trim());

    assertEquals("absender@test.de",
        ((jakarta.mail.internet.InternetAddress) mail.getFrom()[0])
            .getAddress());

    assertEquals("empfaenger@test.de",
        ((jakarta.mail.internet.InternetAddress) mail
            .getRecipients(Message.RecipientType.TO)[0]).getAddress());
  }

  @Test
  void mehrereEmpfaengerWerdenUebernommen() throws Exception
  {
    MimeMessage mail = versendeUndLiefereMail(
        new String[] { "empfaenger1@test.de", "empfaenger2@test.de" }, "Test",
        "Nachricht", new TreeSet<>());

    assertEquals(2, mail.getRecipients(Message.RecipientType.TO).length);
  }

  @Test
  void ccUndBccWerdenUebernommen() throws Exception
  {
    mailSender = new MailSender("localhost", "25", null, null,
        "absender@test.de", "Test Absender", "bcc@test.de", "cc@test.de", false,
        false, 0, null);

    MimeMessage mail = versendeUndLiefereMail(
        new String[] { "empfaenger@test.de" }, "Test", "Nachricht",
        new TreeSet<>());

    assertEquals("cc@test.de", ((jakarta.mail.internet.InternetAddress) mail
        .getRecipients(Message.RecipientType.CC)[0]).getAddress());

    assertEquals("bcc@test.de", ((jakarta.mail.internet.InternetAddress) mail
        .getRecipients(Message.RecipientType.BCC)[0]).getAddress());
  }

  @Test
  void leereCcUndBccWerdenNichtGesetzt() throws Exception
  {
    MimeMessage mail = versendeUndLiefereMail(
        new String[] { "empfaenger@test.de" }, "Test", "Nachricht",
        new TreeSet<>());

    assertNull(mail.getRecipients(Message.RecipientType.CC));
    assertNull(mail.getRecipients(Message.RecipientType.BCC));
  }

  @Test
  void anhangWirdMitDateinameUndInhaltUebernommen() throws Exception
  {
    byte[] dateiInhalt = "Testdatei".getBytes(StandardCharsets.UTF_8);

    MailAnhang anhang = mock(MailAnhang.class);

    when(anhang.getDateiname()).thenReturn("test.txt");
    when(anhang.getAnhang()).thenReturn(dateiInhalt);
    TreeSet<MailAnhang> anhaenge = new TreeSet<>((a, b) -> {
      try
      {
        return a.getDateiname().compareTo(b.getDateiname());
      }
      catch (RemoteException e)
      {
        throw new IllegalStateException(
            "Dateiname des Mailanhangs konnte nicht gelesen werden", e);
      }
    });

    anhaenge.add(anhang);

    MimeMessage mail = versendeUndLiefereMail(
        new String[] { "empfaenger@test.de" }, "Test", "Nachricht", anhaenge);

    Multipart multipart = (Multipart) mail.getContent();

    assertEquals(2, multipart.getCount());

    var anhangTeil = multipart.getBodyPart(1);

    assertEquals("test.txt", anhangTeil.getFileName());

    assertArrayEquals(dateiInhalt, anhangTeil.getInputStream().readAllBytes());
  }

  @Test
  void htmlMailEnthaeltHtmlUndTextalternative() throws Exception
  {
    MimeMessage mail = versendeUndLiefereMail(
        new String[] { "empfaenger@test.de" }, "HTML-Test",
        "<html><body><h1>Hallo</h1></body></html>", new TreeSet<>());

    Multipart multipart = (Multipart) mail.getContent();

    assertEquals(1, multipart.getCount());

    Multipart alternative = (Multipart) multipart.getBodyPart(0).getContent();

    assertEquals(2, alternative.getCount());

    assertTrue(
        alternative.getBodyPart(0).getContent().toString().contains("Hallo"));

    assertTrue(alternative.getBodyPart(1).getContent().toString()
        .contains("<h1>Hallo</h1>"));
  }

  @Test
  void smtpFehlerWirdAlsMessagingExceptionWeitergegeben() throws Exception
  {
    try (
        MockedStatic<Transport> transport = Mockito.mockStatic(Transport.class))
    {
      transport
          .when(() -> Transport.send(any(Message.class), isNull(), isNull()))
          .thenThrow(new MessagingException("SMTP-Fehler"));

      MessagingException exception = assertThrows(MessagingException.class,
          () -> mailSender.sendMail("empfaenger@test.de", "Test", "Nachricht",
              new TreeSet<>()));

      assertTrue(exception.getMessage().contains("Fehler beim Senden"));
    }
  }

  @Test
  void zeilenumbruecheWerdenVereinheitlicht() throws Exception
  {
    MimeMessage mail = versendeUndLiefereMail(
        new String[] { "empfaenger@test.de" }, "Test",
        "Zeile 1\r\nZeile 2\r\nZeile 3", new TreeSet<>());

    Multipart multipart = (Multipart) mail.getContent();

    String inhalt = multipart.getBodyPart(0).getContent().toString();

    assertFalse(inhalt.contains("\r\n"));
    assertTrue(inhalt.contains("Zeile 1\nZeile 2\nZeile 3"));
  }

  @Test
  void gruppenEmpfaengerWerdenUnterstuetzt() throws Exception
  {
    MimeMessage mail = versendeUndLiefereMail(
        new String[] { "Test:test@test.de,test2@test.de;" }, "Test",
        "Nachricht", new TreeSet<>());

    Address[] empfaenger = mail.getRecipients(Message.RecipientType.TO);

    assertEquals(1, empfaenger.length);

    InternetAddress gruppe = (InternetAddress) empfaenger[0];

    assertTrue(gruppe.isGroup());

    InternetAddress[] gruppenmitglieder = gruppe.getGroup(false);

    assertEquals(2, gruppenmitglieder.length);
    assertEquals("test@test.de", gruppenmitglieder[0].getAddress());
    assertEquals("test2@test.de", gruppenmitglieder[1].getAddress());
  }
}
