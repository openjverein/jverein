/**********************************************************************
 * 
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
 **********************************************************************/
package de.jost_net.JVerein.gui.control;

import java.rmi.RemoteException;
import java.util.Map.Entry;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.menu.VeranstaltungMenu;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.VeranstaltungDetailView;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.jost_net.JVerein.rmi.Veranstaltungsart;
import de.jost_net.JVerein.server.VeranstaltungsartImpl;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class VeranstaltungControl extends FilterControl
{

  private JVereinTablePart veranstaltungList;

  public VeranstaltungControl(AbstractView view)
  {
    super(view);
  }

  private DBIterator<Veranstaltung> getIterator()
      throws RemoteException, ApplicationException
  {
    DBIterator<Veranstaltung> veranstaltungen = Einstellungen.getDBService()
        .createList(Veranstaltung.class);

    for (Entry<Filter, Object> entry : getFilter().entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case VERANSTALTUNG_ART:
          veranstaltungen.addFilter("art = ?",
              ((Veranstaltungsart) value).getID());
          break;
        case VERANSTALTER:
          veranstaltungen.addFilter("lower(veranstalter) like ? ",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case BEZEICHNUNG:
          veranstaltungen.addFilter("lower(bezeichnung) like ? ",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case KOMMENTAR:
          veranstaltungen.addFilter("lower(kommentar) like ? ",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case DATUM_VON:
          // Auch Veranstaltungen die nach Von Datum enden, also auch teilweise
          // in das Von/Bis Fenster fallen
          veranstaltungen.addFilter("bis >= ?)", value);
          break;
        case DATUM_BIS:
          // Auch Veranstaltungen die nach Bis Datum enden, aber noch im Von/Bis
          // Fenster beginnen
          veranstaltungen.addFilter("von <= ?", value);
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    return veranstaltungen;
  }

  @Override
  public JVereinTablePart getTablePart()
      throws RemoteException, ApplicationException
  {
    if (veranstaltungList != null)
    {
      return veranstaltungList;
    }
    DBIterator<Veranstaltung> veranstaltungen = getIterator();
    veranstaltungList = new JVereinTablePart(veranstaltungen, null);
    veranstaltungList.addColumn(getIdColumn(), false);
    if (VeranstaltungsartImpl.existierenArten())
    {
      veranstaltungList.addColumn("Art", "art");
    }
    veranstaltungList.addColumn("Bezeichnung", "bezeichnung");
    veranstaltungList.addColumn("Von", "von",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    veranstaltungList.addColumn("Bis", "bis",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    veranstaltungList.addColumn("Veranstalter", "veranstalter");
    veranstaltungList.addColumn("Betrag", "betrag");
    veranstaltungList.addColumn("Kommentar", "kommentar");
    veranstaltungList.setContextMenu(new VeranstaltungMenu(veranstaltungList));
    veranstaltungList.setMulti(true);
    veranstaltungList.setAction(
        new EditAction(VeranstaltungDetailView.class, veranstaltungList));
    VorZurueckControl.setObjektListe(null, null);

    return veranstaltungList;
  }

  @Override
  protected void TabRefresh() throws ApplicationException
  {
    try
    {
      if (veranstaltungList == null)
      {
        return;
      }
      veranstaltungList.removeAll();
      DBIterator<Veranstaltung> veranstaltungen = getIterator();
      while (veranstaltungen.hasNext())
      {
        veranstaltungList.addItem(veranstaltungen.next());
      }
      veranstaltungList.sort();
    }
    catch (RemoteException e1)
    {
      Logger.error("Fehler", e1);
    }
  }

  @Override
  protected String getTableTitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.VERANSTALTUNGEN_TITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableSubtitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.VERANSTALTUNGEN_SUBTITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableDateiname() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.VERANSTALTUNGEN_DATEINAME,
        getFilterText(true));
  }
}
