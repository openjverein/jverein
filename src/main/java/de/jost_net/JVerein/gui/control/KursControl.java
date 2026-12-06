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
import de.jost_net.JVerein.gui.menu.KursMenu;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.KursDetailView;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Kurs;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class KursControl extends FilterControl
{

  private JVereinTablePart kursList;

  public KursControl(AbstractView view)
  {
    super(view);
  }

  private DBIterator<Kurs> getIterator()
      throws RemoteException, ApplicationException
  {
    DBIterator<Kurs> kurse = Einstellungen.getDBService()
        .createList(Kurs.class);

    for (Entry<Filter, Object> entry : getFilter().entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case VERANSTALTER:
          kurse.addFilter("lower(veranstalter) like ? ",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case BEZEICHNUNG:
          kurse.addFilter("lower(bezeichnung) like ? ",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case DATUM_VON:
          // Auch Lehrgänge die nach Von Datum enden, also auch teilweise in das
          // Von/Bis Fenster fallen
          kurse.addFilter("bis >= ?)", value, value);
          break;
        case DATUM_BIS:
          // Auch Lehrgänge die nach Bis Datum enden, aber noch im Von/Bis
          // Fenster beginnen
          kurse.addFilter("von <= ?", value);
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    return kurse;
  }

  @Override
  public JVereinTablePart getTablePart()
      throws RemoteException, ApplicationException
  {
    if (kursList != null)
    {
      return kursList;
    }
    DBIterator<Kurs> kurse = getIterator();
    kursList = new JVereinTablePart(kurse, null);
    kursList.addColumn("Nr", "id-int");
    kursList.addColumn(getGesperrtColumn(), false);
    kursList.addColumn("Bezeichnung", "bezeichnung");
    kursList.addColumn("Von", "von",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    kursList.addColumn("Bis", "bis",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    kursList.addColumn("Veranstalter", "veranstalter");
    kursList.addColumn("Betrag", "betrag");
    kursList.setContextMenu(new KursMenu(kursList));
    kursList.setMulti(true);
    kursList.setAction(new EditAction(KursDetailView.class, kursList));
    VorZurueckControl.setObjektListe(null, null);

    return kursList;
  }

  @Override
  protected void TabRefresh() throws ApplicationException
  {
    try
    {
      if (kursList == null)
      {
        return;
      }
      kursList.removeAll();
      DBIterator<Kurs> lehrgaenge = getIterator();
      while (lehrgaenge.hasNext())
      {
        kursList.addItem(lehrgaenge.next());
      }
      kursList.sort();
    }
    catch (RemoteException e1)
    {
      Logger.error("Fehler", e1);
    }
  }

  @Override
  protected String getTableTitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.KURSE_TITEL, getFilterText(true));
  }

  @Override
  protected String getTableSubtitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.KURSE_SUBTITEL, getFilterText(true));
  }

  @Override
  protected String getTableDateiname() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.KURSE_DATEINAME, getFilterText(true));
  }
}
