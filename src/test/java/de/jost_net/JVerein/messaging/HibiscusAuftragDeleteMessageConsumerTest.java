/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without 
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See 
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 **********************************************************************/
package de.jost_net.JVerein.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Messaging.HibiscusAuftragDeleteMessageConsumer;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.util.AbrechnungslaufUtil;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastBuchung;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.hbci.rmi.SepaSammelTransfer;
import de.willuhn.jameica.hbci.rmi.SepaSammelUeberweisung;
import de.willuhn.jameica.messaging.QueryMessage;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.ApplicationCallback;
import de.willuhn.util.ApplicationException;

public class HibiscusAuftragDeleteMessageConsumerTest
{
  /**
   * Was der Consumer beim Löschen eines Datensatzes getan hat.
   */
  private static class Ergebnis
  {
    // Die gestellte Rückfrage, null ohne Rückfrage
    String frage = null;

    boolean abrechnungslaufGeloescht = false;

    // Die angezeigte Meldung, null ohne Meldung
    String meldung = null;
  }

  private enum Antwort
  {
    JA,
    NEIN,
    // Es kann nicht gefragt werden, z. B. im nicht-interaktiven Server-Modus
    NICHT_MOEGLICH
  }

  /**
   * Lässt den Consumer das Löschen des Objekts verarbeiten.
   * 
   * @param abrl
   *          der Abrechnungslauf des Auftrags, null ohne Abrechnungslauf
   * @param loeschbar
   *          false, wenn der Abrechnungslauf nicht gelöscht werden kann
   */
  private Ergebnis handle(Object geloescht, boolean eigeneLoeschung,
      Abrechnungslauf abrl, boolean loeschbar, Antwort antwort)
      throws Exception
  {
    if (abrl != null)
    {
      when(abrl.getNr()).thenReturn(5);
      when(abrl.getDatum()).thenReturn(new Date());
    }
    ApplicationCallback callback = mock(ApplicationCallback.class);
    if (antwort == Antwort.NICHT_MOEGLICH)
    {
      when(callback.askUser(anyString(), eq(false)))
          .thenThrow(new ApplicationException("Keine Rückfrage möglich"));
    }
    else
    {
      when(callback.askUser(anyString(), eq(false)))
          .thenReturn(antwort == Antwort.JA);
    }

    Ergebnis ergebnis = new Ergebnis();
    try (
        MockedStatic<Application> application = Mockito
            .mockStatic(Application.class);
        MockedStatic<AbrechnungslaufUtil> util = Mockito
            .mockStatic(AbrechnungslaufUtil.class))
    {
      application.when(Application::getCallback).thenReturn(callback);
      if (geloescht instanceof SepaSammelTransfer)
      {
        SepaSammelTransfer<?> auftrag = (SepaSammelTransfer<?>) geloescht;
        util.when(() -> AbrechnungslaufUtil.isEigeneLoeschung(auftrag))
            .thenReturn(eigeneLoeschung);
        util.when(() -> AbrechnungslaufUtil.getAbrechnungslauf(auftrag))
            .thenReturn(abrl);
      }
      if (loeschbar)
      {
        util.when(() -> AbrechnungslaufUtil.getLoeschabfrage(abrl, false))
            .thenReturn("Abrechnungslauf auch löschen?");
      }
      else
      {
        util.when(() -> AbrechnungslaufUtil.getLoeschabfrage(abrl, false))
            .thenThrow(new ApplicationException("Nicht löschbar"));
      }
      util.when(() -> AbrechnungslaufUtil.loeschen(abrl, false))
          .then(invocation -> {
            ergebnis.abrechnungslaufGeloescht = true;
            return null;
          });

      new HibiscusAuftragDeleteMessageConsumer()
          .handleMessage(new QueryMessage(geloescht));

      // Der Auftrag wird von Hibiscus gelöscht, nie von JVerein
      util.verify(() -> AbrechnungslaufUtil.loeschen(abrl, true), never());
    }

    ArgumentCaptor<String> frage = ArgumentCaptor.forClass(String.class);
    verify(callback, Mockito.atMost(1)).askUser(frage.capture(), eq(false));
    if (!frage.getAllValues().isEmpty())
    {
      ergebnis.frage = frage.getValue();
    }
    ArgumentCaptor<String> meldung = ArgumentCaptor.forClass(String.class);
    verify(callback, Mockito.atMost(1)).notifyUser(meldung.capture());
    if (!meldung.getAllValues().isEmpty())
    {
      ergebnis.meldung = meldung.getValue();
    }
    return ergebnis;
  }

  private SepaSammelLastschrift lastschrift(boolean gesendet) throws Exception
  {
    SepaSammelLastschrift auftrag = mock(SepaSammelLastschrift.class);
    when(auftrag.ausgefuehrt()).thenReturn(gesendet);
    return auftrag;
  }

  private void assertKeineRueckfrage(Ergebnis ergebnis)
  {
    assertEquals(null, ergebnis.frage);
    assertFalse(ergebnis.abrechnungslaufGeloescht);
    assertEquals(null, ergebnis.meldung);
  }

  @Test
  @DisplayName("Nicht gesendete Sammellastschrift eines Abrechnungslaufs, Antwort Ja: Abrechnungslauf gelöscht")
  void lastschriftJa() throws Exception
  {
    Ergebnis ergebnis = handle(lastschrift(false), false,
        mock(Abrechnungslauf.class), true, Antwort.JA);
    assertTrue(ergebnis.frage.contains("Abrechnungslauf 5 vom"));
    assertTrue(ergebnis.frage.contains("nicht eingezogen"));
    assertTrue(ergebnis.frage.endsWith("Abrechnungslauf auch löschen?"));
    assertTrue(ergebnis.abrechnungslaufGeloescht);
    assertEquals(null, ergebnis.meldung);
  }

  @Test
  @DisplayName("Nicht gesendete Sammellastschrift eines Abrechnungslaufs, Antwort Nein: Abrechnungslauf bleibt")
  void lastschriftNein() throws Exception
  {
    Ergebnis ergebnis = handle(lastschrift(false), false,
        mock(Abrechnungslauf.class), true, Antwort.NEIN);
    assertTrue(ergebnis.frage.contains("Abrechnungslauf 5 vom"));
    assertFalse(ergebnis.abrechnungslaufGeloescht);
    assertEquals(null, ergebnis.meldung);
  }

  @Test
  @DisplayName("Nicht gesendete Sammelüberweisung eines Abrechnungslaufs: Rückfrage nennt die Gutschriften")
  void ueberweisung() throws Exception
  {
    SepaSammelUeberweisung auftrag = mock(SepaSammelUeberweisung.class);
    Ergebnis ergebnis = handle(auftrag, false, mock(Abrechnungslauf.class),
        true, Antwort.JA);
    assertTrue(ergebnis.frage.contains("Gutschriften"));
    assertTrue(ergebnis.frage.contains("nicht überwiesen"));
    assertTrue(ergebnis.abrechnungslaufGeloescht);
  }

  @Test
  @DisplayName("Rückfrage nicht möglich: Abrechnungslauf bleibt, Meldung")
  void rueckfrageNichtMoeglich() throws Exception
  {
    Ergebnis ergebnis = handle(lastschrift(false), false,
        mock(Abrechnungslauf.class), true, Antwort.NICHT_MOEGLICH);
    assertFalse(ergebnis.abrechnungslaufGeloescht);
    assertTrue(ergebnis.meldung.contains("bleibt bestehen"));
    assertTrue(ergebnis.meldung.endsWith("Keine Rückfrage möglich"));
  }

  @Test
  @DisplayName("Abrechnungslauf nicht löschbar: keine Rückfrage, Meldung")
  void nichtLoeschbar() throws Exception
  {
    Ergebnis ergebnis = handle(lastschrift(false), false,
        mock(Abrechnungslauf.class), false, Antwort.JA);
    assertEquals(null, ergebnis.frage);
    assertFalse(ergebnis.abrechnungslaufGeloescht);
    assertTrue(ergebnis.meldung.contains("bleibt bestehen"));
    assertTrue(ergebnis.meldung.endsWith("Nicht löschbar"));
  }

  @Test
  @DisplayName("Auftrag ohne Abrechnungslauf: keine Rückfrage")
  void ohneAbrechnungslauf() throws Exception
  {
    assertKeineRueckfrage(
        handle(lastschrift(false), false, null, true, Antwort.JA));
  }

  @Test
  @DisplayName("Gesendeter Auftrag: keine Rückfrage")
  void gesendeterAuftrag() throws Exception
  {
    assertKeineRueckfrage(handle(lastschrift(true), false,
        mock(Abrechnungslauf.class), true, Antwort.JA));
  }

  @Test
  @DisplayName("JVerein löscht den Auftrag selbst: keine Rückfrage")
  void eigeneLoeschung() throws Exception
  {
    assertKeineRueckfrage(handle(lastschrift(false), true,
        mock(Abrechnungslauf.class), true, Antwort.JA));
  }

  @Test
  @DisplayName("Anderer Datensatz: keine Rückfrage")
  void andererDatensatz() throws Exception
  {
    assertKeineRueckfrage(handle(mock(SepaSammelLastBuchung.class), false,
        mock(Abrechnungslauf.class), true, Antwort.JA));
  }
}
