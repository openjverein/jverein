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

import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.util.AbrechnungslaufUtil;
import de.jost_net.JVerein.util.Datum;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.hbci.rmi.SepaSammelTransfer;
import de.willuhn.jameica.hbci.rmi.SepaSammelUeberweisung;
import de.willuhn.jameica.messaging.Message;
import de.willuhn.jameica.messaging.MessageConsumer;
import de.willuhn.jameica.messaging.QueryMessage;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

/**
 * Wird benachrichtigt, bevor Hibiscus einen Datensatz löscht. Ist es ein noch
 * nicht gesendeter Auftrag (Sammellastschrift oder Sammelüberweisung) eines
 * Abrechnungslaufs, wird gefragt, ob der Abrechnungslauf mitgelöscht werden
 * soll. Sonst blieben dessen Posten abgerechnet, ohne dass sie eingezogen
 * oder überwiesen werden.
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
    if (!(data instanceof SepaSammelLastschrift)
        && !(data instanceof SepaSammelUeberweisung))
    {
      return;
    }
    SepaSammelTransfer<?> auftrag = (SepaSammelTransfer<?>) data;

    // Ist der Auftrag gesendet, soll der Abrechnungslauf bleiben. Löscht
    // JVerein den Auftrag selbst, ist schon entschieden, was mit dem
    // Abrechnungslauf passiert.
    if (auftrag.ausgefuehrt() || AbrechnungslaufUtil.isEigeneLoeschung(auftrag))
    {
      return;
    }

    Abrechnungslauf abrl = AbrechnungslaufUtil.getAbrechnungslauf(auftrag);
    if (abrl != null)
    {
      frageUndLoesche(abrl, auftrag instanceof SepaSammelUeberweisung);
    }
  }

  /**
   * Fragt, ob der Abrechnungslauf gelöscht werden soll, und löscht ihn dann.
   * Das Löschen des Auftrags in Hibiscus lässt sich hier nicht mehr
   * verhindern.
   */
  private void frageUndLoesche(Abrechnungslauf abrl, boolean ueberweisung)
  {
    String folge = ueberweisung
        ? "gelten seine Gutschriften als erstellt, werden aber nicht "
            + "überwiesen."
        : "gelten seine Posten als abgerechnet, werden aber nicht eingezogen.";
    String lauf = "";
    try
    {
      lauf = "Abrechnungslauf " + abrl.getNr() + " vom "
          + Datum.formatDate(abrl.getDatum());

      // Die Antwort nicht merken lassen, sie gilt nur für diesen
      // Abrechnungslauf
      if (Application.getCallback()
          .askUser("Der Auftrag wurde für den " + lauf + " angelegt.\n"
              + "Bleibt der Abrechnungslauf bestehen, " + folge + "\n\n"
              + AbrechnungslaufUtil.getLoeschabfrage(abrl, false), false))
      {
        AbrechnungslaufUtil.loeschen(abrl, false);
      }
    }
    catch (Exception e)
    {
      // Eine Meldung in der Statusleiste würde Hibiscus gleich überschreiben
      String fehler = "Der " + lauf + " zum gelöschten Auftrag bleibt "
          + "bestehen. Damit " + folge;
      if (e instanceof ApplicationException)
      {
        fehler += "\n" + e.getMessage();
      }
      else
      {
        Logger.error("Fehler beim Löschen des Abrechnungslaufs", e);
      }
      try
      {
        Application.getCallback().notifyUser(fehler);
      }
      catch (Exception e2)
      {
        Logger.error(fehler, e2);
      }
    }
  }

  @Override
  public boolean autoRegister()
  {
    // Per plugin.xml registriert.
    return false;
  }
}
