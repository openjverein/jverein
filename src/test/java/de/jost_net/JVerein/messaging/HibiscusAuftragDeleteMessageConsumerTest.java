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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Messaging.HibiscusAuftragDeleteMessageConsumer;
import de.jost_net.JVerein.gui.action.AbrechnungslaufDeleteAction;
import de.jost_net.JVerein.io.AbrechnungslaufAuftragUtil;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastBuchung;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.messaging.QueryMessage;
import de.willuhn.jameica.system.Application;

public class HibiscusAuftragDeleteMessageConsumerTest
{
  /**
   * Lässt den Consumer das Löschen des Objekts verarbeiten.
   * 
   * @return wie oft nach dem Löschen des Abrechnungslaufs gefragt wurde
   */
  private int handle(Object geloescht, boolean serverMode,
      boolean eigeneLoeschung, Abrechnungslauf abrl) throws Exception
  {
    try (
        MockedStatic<Application> application = Mockito
            .mockStatic(Application.class);
        MockedStatic<AbrechnungslaufAuftragUtil> util = Mockito
            .mockStatic(AbrechnungslaufAuftragUtil.class);
        MockedConstruction<AbrechnungslaufDeleteAction> action = Mockito
            .mockConstruction(AbrechnungslaufDeleteAction.class))
    {
      application.when(Application::inServerMode).thenReturn(serverMode);
      if (geloescht instanceof SepaSammelLastschrift)
      {
        SepaSammelLastschrift auftrag = (SepaSammelLastschrift) geloescht;
        util.when(() -> AbrechnungslaufAuftragUtil.isEigeneLoeschung(auftrag))
            .thenReturn(eigeneLoeschung);
        util.when(() -> AbrechnungslaufAuftragUtil.getAbrechnungslauf(auftrag))
            .thenReturn(abrl);
      }

      new HibiscusAuftragDeleteMessageConsumer()
          .handleMessage(new QueryMessage(geloescht));

      for (AbrechnungslaufDeleteAction a : action.constructed())
      {
        verify(a).handleAuftragGeloescht(abrl,
            (SepaSammelLastschrift) geloescht);
      }
      return action.constructed().size();
    }
  }

  private SepaSammelLastschrift auftrag(boolean gesendet) throws Exception
  {
    SepaSammelLastschrift auftrag = mock(SepaSammelLastschrift.class);
    when(auftrag.ausgefuehrt()).thenReturn(gesendet);
    return auftrag;
  }

  @Test
  @DisplayName("Nicht gesendeter Auftrag eines Abrechnungslaufs: Rückfrage")
  void nichtGesendeterAuftrag() throws Exception
  {
    assertEquals(1,
        handle(auftrag(false), false, false, mock(Abrechnungslauf.class)));
  }

  @Test
  @DisplayName("Auftrag ohne Abrechnungslauf: keine Rückfrage")
  void ohneAbrechnungslauf() throws Exception
  {
    assertEquals(0, handle(auftrag(false), false, false, null));
  }

  @Test
  @DisplayName("Gesendeter Auftrag: keine Rückfrage")
  void gesendeterAuftrag() throws Exception
  {
    assertEquals(0,
        handle(auftrag(true), false, false, mock(Abrechnungslauf.class)));
  }

  @Test
  @DisplayName("JVerein löscht den Auftrag selbst: keine Rückfrage")
  void eigeneLoeschung() throws Exception
  {
    assertEquals(0,
        handle(auftrag(false), false, true, mock(Abrechnungslauf.class)));
  }

  @Test
  @DisplayName("Ohne Oberfläche: keine Rückfrage")
  void serverMode() throws Exception
  {
    assertEquals(0,
        handle(auftrag(false), true, false, mock(Abrechnungslauf.class)));
  }

  @Test
  @DisplayName("Anderer Datensatz: keine Rückfrage")
  void andererDatensatz() throws Exception
  {
    assertEquals(0, handle(mock(SepaSammelLastBuchung.class), false, false,
        mock(Abrechnungslauf.class)));
  }
}
