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
package de.jost_net.JVerein.io;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.AbrechnungslaufAuftrag;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.hbci.Settings;
import de.willuhn.jameica.hbci.messaging.ObjectDeletedMessage;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.system.Application;
import de.willuhn.util.ApplicationException;

/**
 * Verknüpfung zwischen Abrechnungsläufen und den Aufträgen
 * (Sammellastschriften), die für sie in Hibiscus angelegt wurden.
 */
public class AbrechnungslaufAuftragUtil
{
  // IDs der Aufträge, die JVerein gerade selbst in Hibiscus löscht
  private static final Set<String> eigeneLoeschungen = Collections
      .synchronizedSet(new HashSet<>());

  private AbrechnungslaufAuftragUtil()
  {
  }

  /**
   * Speichert, dass der Auftrag für den Abrechnungslauf angelegt wurde.
   */
  public static void verknuepfen(Abrechnungslauf abrl,
      SepaSammelLastschrift auftrag)
      throws RemoteException, ApplicationException
  {
    AbrechnungslaufAuftrag verknuepfung = Einstellungen.getDBService()
        .createObject(AbrechnungslaufAuftrag.class, null);
    verknuepfung.setAbrechnungslauf(abrl);
    verknuepfung.setHibiscusId(auftrag.getID());
    verknuepfung.store();
  }

  /**
   * @return die Verknüpfungen des Abrechnungslaufs, auch solche, deren Auftrag
   *         in Hibiscus nicht mehr existiert
   */
  public static List<AbrechnungslaufAuftrag> getVerknuepfungen(
      Abrechnungslauf abrl) throws RemoteException
  {
    DBIterator<AbrechnungslaufAuftrag> it = Einstellungen.getDBService()
        .createList(AbrechnungslaufAuftrag.class);
    it.addFilter("abrechnungslauf = ?", Integer.valueOf(abrl.getID()));
    List<AbrechnungslaufAuftrag> verknuepfungen = new ArrayList<>();
    while (it.hasNext())
    {
      verknuepfungen.add(it.next());
    }
    return verknuepfungen;
  }

  /**
   * @return der verknüpfte Auftrag oder null, wenn er in Hibiscus nicht mehr
   *         existiert
   */
  public static SepaSammelLastschrift getAuftrag(
      AbrechnungslaufAuftrag verknuepfung) throws RemoteException
  {
    DBIterator<SepaSammelLastschrift> it = Settings.getDBService()
        .createList(SepaSammelLastschrift.class);
    it.addFilter("id = ?", Long.valueOf(verknuepfung.getHibiscusId()));
    return it.hasNext() ? it.next() : null;
  }

  /**
   * @return der Abrechnungslauf, für den der Auftrag angelegt wurde, oder null,
   *         wenn es keinen gibt
   */
  public static Abrechnungslauf getAbrechnungslauf(
      SepaSammelLastschrift auftrag) throws RemoteException
  {
    DBIterator<AbrechnungslaufAuftrag> it = Einstellungen.getDBService()
        .createList(AbrechnungslaufAuftrag.class);
    it.addFilter("hibiscusid = ?", Long.valueOf(auftrag.getID()));
    return it.hasNext() ? it.next().getAbrechnungslauf() : null;
  }

  /**
   * Löscht den Auftrag in Hibiscus. Anders als beim Löschen in Hibiscus wird
   * nicht gefragt, ob der Abrechnungslauf mitgelöscht werden soll.
   */
  public static void loeschen(SepaSammelLastschrift auftrag)
      throws RemoteException, ApplicationException
  {
    String id = auftrag.getID();
    eigeneLoeschungen.add(id);
    try
    {
      auftrag.delete();
    }
    finally
    {
      eigeneLoeschungen.remove(id);
    }
    // Damit Hibiscus seine Listen aktualisiert
    Application.getMessagingFactory()
        .sendMessage(new ObjectDeletedMessage(auftrag, id));
  }

  /**
   * @return true, wenn JVerein den Auftrag gerade mit
   *         {@link #loeschen(SepaSammelLastschrift)} löscht
   */
  public static boolean isEigeneLoeschung(SepaSammelLastschrift auftrag)
      throws RemoteException
  {
    return eigeneLoeschungen.contains(auftrag.getID());
  }
}
