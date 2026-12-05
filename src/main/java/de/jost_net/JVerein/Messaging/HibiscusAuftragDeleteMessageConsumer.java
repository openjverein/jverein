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
package de.jost_net.JVerein.Messaging;

import de.jost_net.JVerein.gui.action.AbrechnungslaufDeleteAction;
import de.jost_net.JVerein.io.AbrechnungslaufAuftragUtil;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.messaging.Message;
import de.willuhn.jameica.messaging.MessageConsumer;
import de.willuhn.jameica.messaging.QueryMessage;
import de.willuhn.jameica.system.Application;

/**
 * Wird benachrichtigt, bevor Hibiscus einen Datensatz löscht. Ist es ein noch
 * nicht gesendeter Auftrag (Sammellastschrift) eines Abrechnungslaufs, wird
 * gefragt, ob der Abrechnungslauf mitgelöscht werden soll. Sonst blieben
 * dessen Posten abgerechnet, ohne dass sie eingezogen werden.
 */
public class HibiscusAuftragDeleteMessageConsumer implements MessageConsumer
{
  @SuppressWarnings("rawtypes")
  @Override
  public Class[] getExpectedMessageTypes()
  {
    return new Class[] { QueryMessage.class };
  }

  @Override
  public void handleMessage(Message message) throws Exception
  {
    Object data = ((QueryMessage) message).getData();
    if (!(data instanceof SepaSammelLastschrift))
    {
      return;
    }
    SepaSammelLastschrift auftrag = (SepaSammelLastschrift) data;

    // Ohne Oberfläche kann nicht gefragt werden. Ist der Auftrag gesendet,
    // soll der Abrechnungslauf bleiben. Löscht JVerein den Auftrag selbst, ist
    // schon entschieden, was mit dem Abrechnungslauf passiert.
    if (Application.inServerMode() || auftrag.ausgefuehrt()
        || AbrechnungslaufAuftragUtil.isEigeneLoeschung(auftrag))
    {
      return;
    }

    Abrechnungslauf abrl = AbrechnungslaufAuftragUtil
        .getAbrechnungslauf(auftrag);
    if (abrl != null)
    {
      new AbrechnungslaufDeleteAction().handleAuftragGeloescht(abrl, auftrag);
    }
  }

  @Override
  public boolean autoRegister()
  {
    // Per plugin.xml registriert.
    return false;
  }
}
