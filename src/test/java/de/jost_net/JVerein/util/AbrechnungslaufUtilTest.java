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
package de.jost_net.JVerein.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.hbci.rmi.SepaSammelUeberweisung;
import de.willuhn.jameica.messaging.MessagingFactory;
import de.willuhn.jameica.system.Application;
import de.willuhn.util.ApplicationException;

public class AbrechnungslaufUtilTest
{
  @Test
  @DisplayName("Eigene Löschung nur während des Löschens durch JVerein")
  void loeschenIstEigeneLoeschung() throws Exception
  {
    SepaSammelLastschrift auftrag = mock(SepaSammelLastschrift.class);
    when(auftrag.getID()).thenReturn("7");
    // Die Sammelüberweisung mit derselben Nummer ist ein anderer Auftrag
    SepaSammelUeberweisung anderer = mock(SepaSammelUeberweisung.class);
    when(anderer.getID()).thenReturn("7");
    doAnswer(invocation -> {
      assertTrue(AbrechnungslaufUtil.isEigeneLoeschung(auftrag));
      assertFalse(AbrechnungslaufUtil.isEigeneLoeschung(anderer));
      return null;
    }).when(auftrag).delete();

    assertFalse(AbrechnungslaufUtil.isEigeneLoeschung(auftrag));
    try (MockedStatic<Application> application = Mockito
        .mockStatic(Application.class))
    {
      application.when(Application::getMessagingFactory)
          .thenReturn(mock(MessagingFactory.class));
      AbrechnungslaufUtil.loescheAuftrag(auftrag);
    }
    verify(auftrag).delete();
    assertFalse(AbrechnungslaufUtil.isEigeneLoeschung(auftrag));
  }

  @Test
  @DisplayName("Keine eigene Löschung mehr nach gescheitertem Löschen")
  void loeschenGescheitert() throws Exception
  {
    SepaSammelUeberweisung auftrag = mock(SepaSammelUeberweisung.class);
    when(auftrag.getID()).thenReturn("7");
    doThrow(new ApplicationException("Fehler")).when(auftrag).delete();

    assertThrows(ApplicationException.class,
        () -> AbrechnungslaufUtil.loescheAuftrag(auftrag));
    assertFalse(AbrechnungslaufUtil.isEigeneLoeschung(auftrag));
  }
}
