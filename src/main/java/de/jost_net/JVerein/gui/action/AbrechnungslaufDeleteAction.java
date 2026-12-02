/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.gui.action;

import java.rmi.RemoteException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Date;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.DBTools.DBTransaction;
import de.jost_net.JVerein.io.AbrechnungslaufAuftragUtil;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.AbrechnungslaufAuftrag;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.jost_net.JVerein.rmi.ZusatzbetragAbrechnungslauf;
import de.jost_net.JVerein.util.Datum;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.datasource.rmi.ResultSetExtractor;
import de.willuhn.jameica.gui.dialogs.YesNoDialog;
import de.willuhn.jameica.hbci.rmi.SepaSammelLastschrift;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

/**
 * Löschen eines Abrechnungslaufes
 */
public class AbrechnungslaufDeleteAction extends DeleteAction
{
  @Override
  protected String getText(JVereinDBObject object[])
      throws RemoteException, ApplicationException
  {
    if (object == null || object.length == 0
        || !(object[0] instanceof Abrechnungslauf))
    {
      throw new ApplicationException("Kein Abrechnungslauf ausgewählt");
    }
    return getText((Abrechnungslauf) object[0], null);
  }

  /**
   * Prüft, ob der Abrechnungslauf gelöscht werden kann, und liefert den Text
   * der Löschabfrage.
   * 
   * @param abrl
   *          der Abrechnungslauf
   * @param geloeschterAuftrag
   *          der Auftrag des Abrechnungslaufs, den Hibiscus gerade selbst
   *          löscht, sonst null
   */
  private String getText(Abrechnungslauf abrl,
      SepaSammelLastschrift geloeschterAuftrag)
      throws RemoteException, ApplicationException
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

    String hinweis = getAuftragHinweis(abrl, geloeschterAuftrag);
    // Löscht Hibiscus gerade den Auftrag, geht es darum, ob der
    // Abrechnungslauf zusätzlich gelöscht wird
    String auch = geloeschterAuftrag == null ? "" : "auch ";
    if (!spendenbescheinigung && !rechnung)
    {
      if (geloeschterAuftrag != null)
      {
        return hinweis + "Abrechnungslauf auch löschen?";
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
          + "Abrechnungslauf und Spendenbescheinigungen " + auch
          + "löschen?";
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
   * Liefert den Hinweis der Löschabfrage zu den Aufträgen, die für den
   * Abrechnungslauf in Hibiscus angelegt wurden.
   */
  private String getAuftragHinweis(Abrechnungslauf abrl,
      SepaSammelLastschrift geloeschterAuftrag) throws RemoteException
  {
    boolean offen = false;
    boolean gesendet = false;
    boolean fehlt = false;
    for (AbrechnungslaufAuftrag verknuepfung : AbrechnungslaufAuftragUtil
        .getVerknuepfungen(abrl))
    {
      if (isAuftrag(verknuepfung, geloeschterAuftrag))
      {
        continue;
      }
      SepaSammelLastschrift auftrag = AbrechnungslaufAuftragUtil
          .getAuftrag(verknuepfung);
      if (auftrag == null)
      {
        fehlt = true;
      }
      else if (auftrag.ausgefuehrt())
      {
        gesendet = true;
      }
      else
      {
        offen = true;
      }
    }

    String hinweis = "";
    if (gesendet)
    {
      hinweis += "Hibiscus hat die Lastschriften dieses Abrechnungslaufs "
          + "schon an die Bank gesendet.\n"
          + "Nach dem Löschen können dieselben Posten erneut abgerechnet "
          + "und ein zweites Mal eingezogen werden.\n\n";
    }
    if (fehlt)
    {
      hinweis += "Der Auftrag zu diesem Abrechnungslauf existiert in "
          + "Hibiscus nicht mehr.\n"
          + "Wurde er vorher an die Bank gesendet, können dieselben Posten "
          + "nach dem Löschen erneut abgerechnet und ein zweites Mal "
          + "eingezogen werden.\n\n";
    }
    if (offen)
    {
      hinweis += "Der noch nicht gesendete Auftrag in Hibiscus wird "
          + "mitgelöscht.\n\n";
    }
    return hinweis;
  }

  private boolean isAuftrag(AbrechnungslaufAuftrag verknuepfung,
      SepaSammelLastschrift auftrag) throws RemoteException
  {
    return auftrag != null
        && auftrag.getID().equals(verknuepfung.getHibiscusId());
  }

  /**
   * Fragt, ob der Abrechnungslauf gelöscht werden soll, weil Hibiscus gerade
   * einen noch nicht gesendeten Auftrag des Abrechnungslaufs löscht, und löscht
   * ihn dann. Das Löschen des Auftrags lässt sich hier nicht mehr verhindern.
   * 
   * @param abrl
   *          der Abrechnungslauf
   * @param geloeschterAuftrag
   *          der Auftrag, den Hibiscus gerade löscht
   */
  public void handleAuftragGeloescht(Abrechnungslauf abrl,
      SepaSammelLastschrift geloeschterAuftrag)
  {
    String lauf = "";
    try
    {
      lauf = "Abrechnungslauf " + abrl.getNr() + " vom "
          + Datum.formatDate(abrl.getDatum());

      YesNoDialog d = new YesNoDialog(YesNoDialog.POSITION_CENTER);
      d.setTitle("Abrechnungslauf löschen");
      d.setText("Der Auftrag wurde für den " + lauf + " angelegt.\n"
          + "Bleibt der Abrechnungslauf bestehen, gelten seine Posten als "
          + "abgerechnet, werden aber nicht eingezogen.\n\n"
          + getText(abrl, geloeschterAuftrag));
      if ((Boolean) d.open())
      {
        loeschen(abrl, geloeschterAuftrag);
      }
    }
    catch (OperationCanceledException e)
    {
      // Dialog geschlossen, der Abrechnungslauf bleibt bestehen
    }
    catch (Exception e)
    {
      // Eine Meldung in der Statusleiste würde Hibiscus gleich überschreiben
      String fehler = "Der " + lauf + " zum gelöschten Auftrag bleibt "
          + "bestehen. Seine Posten gelten als abgerechnet, werden aber "
          + "nicht eingezogen.";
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
  protected void doDelete(JVereinDBObject object, Integer selection)
      throws RemoteException, ApplicationException
  {
    if (!(object instanceof Abrechnungslauf))
    {
      return;
    }
    loeschen((Abrechnungslauf) object, null);
  }

  private void loeschen(Abrechnungslauf abrl,
      SepaSammelLastschrift geloeschterAuftrag)
      throws RemoteException, ApplicationException
  {
    // Zuerst die noch nicht gesendeten Aufträge in Hibiscus löschen. Scheitert
    // danach das Löschen des Abrechnungslaufs, bleibt ein Abrechnungslauf,
    // dessen Auftrag fehlt und vor dem die Löschabfrage warnt. Andersherum
    // bliebe ein Auftrag ohne Abrechnungslauf, dessen Posten ein zweites Mal
    // abgerechnet würden.
    for (AbrechnungslaufAuftrag verknuepfung : AbrechnungslaufAuftragUtil
        .getVerknuepfungen(abrl))
    {
      if (isAuftrag(verknuepfung, geloeschterAuftrag))
      {
        continue;
      }
      SepaSammelLastschrift auftrag = AbrechnungslaufAuftragUtil
          .getAuftrag(verknuepfung);
      if (auftrag != null && !auftrag.ausgefuehrt())
      {
        AbrechnungslaufAuftragUtil.loeschen(auftrag);
      }
    }

    try
    {
      DBTransaction.starten();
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
      DBTransaction.commit();
    }
    catch (Exception e)
    {
      DBTransaction.rollback();
      throw e;
    }
  }

  @Override
  protected boolean supportsMulti()
  {
    // Multi Selection ist nicht geplant
    // Der Check oben ist für genau einen Abrechnungslauf
    return false;
  }
}
