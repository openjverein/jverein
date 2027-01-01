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

import java.rmi.RemoteException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.DBTools.DBTransaction;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.jost_net.JVerein.rmi.ZusatzbetragAbrechnungslauf;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.datasource.rmi.ResultSetExtractor;
import de.willuhn.jameica.hbci.Settings;
import de.willuhn.jameica.hbci.messaging.ObjectDeletedMessage;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.hbci.rmi.SepaSammelTransfer;
import de.willuhn.jameica.hbci.rmi.SepaSammelUeberweisung;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

/**
 * Löschen von Abrechnungsläufen samt dem Auftrag, der für sie in Hibiscus
 * angelegt wurde: bei Gutschriften eine Sammelüberweisung, sonst eine
 * Sammellastschrift.
 */
public class AbrechnungslaufUtil
{
  // Die Aufträge, die JVerein gerade selbst in Hibiscus löscht
  private static final Set<String> eigeneLoeschungen = Collections
      .synchronizedSet(new HashSet<>());

  private AbrechnungslaufUtil()
  {
  }

  /**
   * Prüft, ob der Abrechnungslauf gelöscht werden kann, und liefert den Text
   * der Löschabfrage.
   *
   * @param abrl
   *          der Abrechnungslauf
   * @param mitAuftrag
   *          false, wenn Hibiscus den Auftrag des Abrechnungslaufs gerade
   *          selbst löscht und nur noch gefragt wird, ob der Abrechnungslauf
   *          auch gelöscht werden soll
   * @throws ApplicationException
   *           wenn der Abrechnungslauf nicht gelöscht werden kann
   */
  public static String getLoeschabfrage(Abrechnungslauf abrl,
      boolean mitAuftrag) throws RemoteException, ApplicationException
  {
    // Prüfen ob der Abrechnungslauf abgeschlossen ist
    if (abrl.getAbgeschlossen())
    {
      throw new ApplicationException(
          "Abgeschlossene Abrechnungsläufe können nicht gelöscht werden!");
    }

    // Prüfe, ob einer der erzeugten Buchungen bereits abgeschlossen ist
    final DBService service = Einstellungen.getDBService();
    String sql1 = "SELECT jahresabschluss.bis from jahresabschluss "
        + "order by jahresabschluss.bis desc";
    Date bis = (Date) service.execute(sql1, new Object[] {},
        new ResultSetExtractor()
        {
          @Override
          public Object extract(ResultSet rs)
              throws RemoteException, SQLException
          {
            if (rs.next())
            {
              return rs.getDate(1);
            }
            return null;
          }
        });
    if (bis != null)
    // Es gibt Jahresabschlüsse und bis ist das letzte Datum
    {
      // Check ob eine Buchung des Abrechnungslaufen vor dem bis Datum liegt
      String sql2 = "SELECT DISTINCT buchung.id from buchung "
          + "WHERE (abrechnungslauf = ? and datum <= ?) ";
      boolean abgeschlossen = (boolean) service.execute(sql2,
          new Object[] { abrl.getID(), bis }, new ResultSetExtractor()
          {
            @Override
            public Object extract(ResultSet rs)
                throws RemoteException, SQLException
            {
              if (rs.next())
              {
                return true;
              }
              return false;
            }
          });
      if (abgeschlossen)
      {
        throw new ApplicationException(
            "Der Abrechnungslauf enthält abgeschlossene Buchungen und kann darum nicht gelöscht werden!");
      }
    }

    // Check ob einer der Buchungen des Abrechnungslaufs
    // eine Spendenbescheinigung zugeordnet ist
    String sql3 = "SELECT DISTINCT buchung.id from buchung "
        + "WHERE (abrechnungslauf = ? and spendenbescheinigung IS NOT NULL) ";
    boolean spendenbescheinigung = (boolean) service.execute(sql3,
        new Object[] { abrl.getID() }, new ResultSetExtractor()
        {
          @Override
          public Object extract(ResultSet rs)
              throws RemoteException, SQLException
          {
            if (rs.next())
            {
              return true;
            }
            return false;
          }
        });

    // Check ob einer der Buchungen des Abrechnungslaufs
    // einer Rechnung zugeordnet ist
    String sql4 = "SELECT DISTINCT " + Sollbuchung.TABLE_NAME_ID + " from "
        + Sollbuchung.TABLE_NAME + " WHERE (" + Sollbuchung.ABRECHNUNGSLAUF
        + " = ? and " + Sollbuchung.RECHNUNG + " IS NOT NULL) ";
    boolean rechnung = (boolean) service.execute(sql4,
        new Object[] { abrl.getID() }, new ResultSetExtractor()
        {
          @Override
          public Object extract(ResultSet rs)
              throws RemoteException, SQLException
          {
            if (rs.next())
            {
              return true;
            }
            return false;
          }
        });

    String hinweis = mitAuftrag ? getAuftragHinweis(abrl) : "";
    // Löscht Hibiscus gerade den Auftrag, geht es darum, ob der
    // Abrechnungslauf zusätzlich gelöscht wird
    String auch = mitAuftrag ? "" : "auch ";
    if (!spendenbescheinigung && !rechnung)
    {
      if (!mitAuftrag)
      {
        return "Abrechnungslauf auch löschen?";
      }
      return hinweis + "Wollen Sie diesen Abrechnungslauf wirklich löschen?";
    }
    else if (!spendenbescheinigung && rechnung)
    {
      return hinweis + "Der Abrechnungslauf enthält Sollbuchungen denen eine "
          + "Rechnung zugeordnet ist.\n"
          + "Sie können nur zusammen gelöscht werden.\n"
          + "Abrechnungslauf und Rechnungen " + auch + "löschen?";
    }
    else if (spendenbescheinigung && !rechnung)
    {
      return hinweis + "Der Abrechnungslauf enthält Buchungen denen eine "
          + "Spendenbescheinigung zugeordnet ist.\n"
          + "Sie können nur zusammen gelöscht werden.\n"
          + "Abrechnungslauf und Spendenbescheinigungen " + auch + "löschen?";
    }
    else if (spendenbescheinigung && rechnung)
    {
      return hinweis + "Der Abrechnungslauf enthält Buchungen denen eine "
          + "Spendenbescheinigung zugeordnet ist\n"
          + "und Sollbuchungen denen eine Rechnung zugeordnet ist.\n"
          + "Sie können nur zusammen gelöscht werden.\n"
          + "Abrechnungslauf, Spendenbescheinigungen und Rechnungen " + auch
          + "löschen?";
    }
    return "";
  }

  /**
   * Liefert den Hinweis der Löschabfrage zum Auftrag, der für den
   * Abrechnungslauf in Hibiscus angelegt wurde.
   */
  private static String getAuftragHinweis(Abrechnungslauf abrl)
      throws RemoteException
  {
    if (abrl.getHibiscusAuftragId() == null)
    {
      return "";
    }
    SepaSammelTransfer<?> auftrag = getAuftrag(abrl);
    if (auftrag != null && !auftrag.ausgefuehrt())
    {
      return "Der noch nicht gesendete Auftrag in Hibiscus wird "
          + "mitgelöscht.\n\n";
    }

    boolean gutschrift = isGutschrift(abrl);
    if (auftrag != null)
    {
      if (gutschrift)
      {
        return "Hibiscus hat die Überweisungen dieses Abrechnungslaufs "
            + "schon an die Bank gesendet.\n"
            + "Nach dem Löschen können dieselben Gutschriften erneut erstellt "
            + "und ein zweites Mal überwiesen werden.\n\n";
      }
      return "Hibiscus hat die Lastschriften dieses Abrechnungslaufs "
          + "schon an die Bank gesendet.\n"
          + "Nach dem Löschen können dieselben Posten erneut abgerechnet "
          + "und ein zweites Mal eingezogen werden.\n\n";
    }

    if (gutschrift)
    {
      return "Der Auftrag zu diesem Abrechnungslauf existiert in "
          + "Hibiscus nicht mehr.\n"
          + "Wurde er vorher an die Bank gesendet, können dieselben "
          + "Gutschriften nach dem Löschen erneut erstellt und ein zweites "
          + "Mal überwiesen werden.\n\n";
    }
    return "Der Auftrag zu diesem Abrechnungslauf existiert in "
        + "Hibiscus nicht mehr.\n"
        + "Wurde er vorher an die Bank gesendet, können dieselben Posten "
        + "nach dem Löschen erneut abgerechnet und ein zweites Mal "
        + "eingezogen werden.\n\n";
  }

  /**
   * Löscht den Abrechnungslauf mit allem, was er erzeugt hat.
   *
   * @param abrl
   *          der Abrechnungslauf
   * @param mitAuftrag
   *          true, wenn auch der noch nicht gesendete Auftrag in Hibiscus
   *          gelöscht werden soll; false, wenn Hibiscus ihn gerade selbst
   *          löscht
   */
  public static void loeschen(Abrechnungslauf abrl, boolean mitAuftrag)
      throws RemoteException, ApplicationException
  {
    // Zuerst den noch nicht gesendeten Auftrag in Hibiscus löschen. Scheitert
    // danach das Löschen des Abrechnungslaufs, bleibt ein Abrechnungslauf,
    // dessen Auftrag fehlt und vor dem die Löschabfrage warnt. Andersherum
    // bliebe ein Auftrag ohne Abrechnungslauf, dessen Posten ein zweites Mal
    // abgerechnet würden.
    if (mitAuftrag)
    {
      SepaSammelTransfer<?> auftrag = getAuftrag(abrl);
      if (auftrag != null && !auftrag.ausgefuehrt())
      {
        loescheAuftrag(auftrag);
      }
    }

    try
    {
      DBTransaction.run(() -> {
        DBIterator<Buchung> it = Einstellungen.getDBService()
            .createList(Buchung.class);
        it.addFilter("abrechnungslauf = ?", new Object[] { abrl.getID() });
        while (it.hasNext())
        {
          Buchung bu = it.next();
          if (bu.getSpendenbescheinigung() != null)
            bu.getSpendenbescheinigung().delete();
          try
          {
            bu.delete();
          }
          catch (RemoteException ignore)
          {
            // Ignorieren, da die Exception auftritt, wenn die Buchung bereits
            // gelöscht wurde, z. B. bei Splitbuchungen.
          }
        }
        DBIterator<Sollbuchung> sollbIt = Einstellungen.getDBService()
            .createList(Sollbuchung.class);
        sollbIt.addFilter(Sollbuchung.ABRECHNUNGSLAUF + " = ?",
            new Object[] { abrl.getID() });
        while (sollbIt.hasNext())
        {
          Sollbuchung sollb = sollbIt.next();
          if (sollb.getRechnung() != null)
            sollb.getRechnung().delete();
          sollb.delete();
        }
        it = Einstellungen.getDBService()
            .createList(ZusatzbetragAbrechnungslauf.class);
        it.addFilter("abrechnungslauf = ?", abrl.getID());
        while (it.hasNext())
        {
          ZusatzbetragAbrechnungslauf za = (ZusatzbetragAbrechnungslauf) it
              .next();
          Zusatzbetrag z = (Zusatzbetrag) Einstellungen.getDBService()
              .createObject(Zusatzbetrag.class, za.getZusatzbetrag().getID());
          try
          {
            z.vorherigeFaelligkeit();
          }
          catch (RemoteException e)
          {
            // Ignorieren, da die Exeption auftritt wenn das Fälligkeitsdatum
            // nicht weiter zurückgesetzt werden kann
          }
          z.setAusfuehrung(za.getLetzteAusfuehrung());
          z.store();
        }
        it = Einstellungen.getDBService().createList(Lastschrift.class);
        it.addFilter("abrechnungslauf = ?", abrl.getID());
        while (it.hasNext())
        {
          Lastschrift la = (Lastschrift) it.next();
          la.delete();
        }
        abrl.delete();
      });
    }
    catch (ApplicationException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      Logger.error("Fehler beim Löschen des Abrechnungslaufs", e);
      throw new ApplicationException(
          "Fehler beim Löschen des Abrechnungslaufs");
    }
  }

  /**
   * @return true, wenn der Abrechnungslauf Gutschriften erstellt hat. Sein
   *         Auftrag in Hibiscus ist dann eine Sammelüberweisung, sonst eine
   *         Sammellastschrift.
   */
  private static boolean isGutschrift(Abrechnungslauf abrl)
      throws RemoteException
  {
    return Integer.valueOf(Abrechnungsmodi.GUTSCHRIFT).equals(abrl.getModus());
  }

  /**
   * @return der Auftrag, der für den Abrechnungslauf in Hibiscus angelegt
   *         wurde, oder null, wenn keiner angelegt wurde oder er in Hibiscus
   *         nicht mehr existiert
   */
  public static SepaSammelTransfer<?> getAuftrag(Abrechnungslauf abrl)
      throws RemoteException
  {
    Long id = abrl.getHibiscusAuftragId();
    if (id == null)
    {
      return null;
    }
    DBIterator<SepaSammelTransfer<?>> it = Settings.getDBService()
        .createList(isGutschrift(abrl) ? SepaSammelUeberweisung.class
            : SepaSammelLastschrift.class);
    it.addFilter("id = ?", id);
    return it.hasNext() ? it.next() : null;
  }

  /**
   * @return der Abrechnungslauf, für den der Auftrag angelegt wurde, oder null,
   *         wenn es keinen gibt
   */
  public static Abrechnungslauf getAbrechnungslauf(
      SepaSammelTransfer<?> auftrag) throws RemoteException
  {
    DBIterator<Abrechnungslauf> it = Einstellungen.getDBService()
        .createList(Abrechnungslauf.class);
    it.addFilter("hibiscusauftrag = ?", Long.valueOf(auftrag.getID()));
    while (it.hasNext())
    {
      // Sammelüberweisungen und Sammellastschriften haben in Hibiscus
      // getrennte Nummernkreise
      Abrechnungslauf abrl = it.next();
      if (isGutschrift(abrl) == (auftrag instanceof SepaSammelUeberweisung))
      {
        return abrl;
      }
    }
    return null;
  }

  /**
   * Löscht den Auftrag in Hibiscus. Anders als beim Löschen in Hibiscus wird
   * nicht gefragt, ob der Abrechnungslauf mitgelöscht werden soll.
   */
  public static void loescheAuftrag(SepaSammelTransfer<?> auftrag)
      throws RemoteException, ApplicationException
  {
    String id = auftrag.getID();
    String schluessel = getSchluessel(auftrag);
    eigeneLoeschungen.add(schluessel);
    try
    {
      auftrag.delete();
    }
    finally
    {
      eigeneLoeschungen.remove(schluessel);
    }
    // Damit Hibiscus seine Listen aktualisiert
    Application.getMessagingFactory()
        .sendMessage(new ObjectDeletedMessage(auftrag, id));
  }

  /**
   * @return true, wenn JVerein den Auftrag gerade mit
   *         {@link #loescheAuftrag(SepaSammelTransfer)} löscht
   */
  public static boolean isEigeneLoeschung(SepaSammelTransfer<?> auftrag)
      throws RemoteException
  {
    return eigeneLoeschungen.contains(getSchluessel(auftrag));
  }

  private static String getSchluessel(SepaSammelTransfer<?> auftrag)
      throws RemoteException
  {
    return (auftrag instanceof SepaSammelUeberweisung ? "ueberweisung-"
        : "lastschrift-") + auftrag.getID();
  }
}
