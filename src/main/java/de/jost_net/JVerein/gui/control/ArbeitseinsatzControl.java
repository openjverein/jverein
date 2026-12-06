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
package de.jost_net.JVerein.gui.control;

import java.rmi.RemoteException;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.menu.ArbeitseinsatzMenu;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.ArbeitseinsatzDetailView;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Arbeitseinsatz;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.formatter.CurrencyFormatter;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class ArbeitseinsatzControl extends FilterControl
{

  private JVereinTablePart arbeitseinsatzList;

  public ArbeitseinsatzControl(AbstractView view)
  {
    super(view);
  }

  @Override
  public JVereinTablePart getTablePart()
      throws RemoteException, ApplicationException
  {
    if (arbeitseinsatzList != null)
    {
      return arbeitseinsatzList;
    }

    DBIterator<Arbeitseinsatz> arbeitseinsaetze = Einstellungen
        .getList(Arbeitseinsatz.class, getFilter());
    arbeitseinsatzList = new JVereinTablePart(arbeitseinsaetze, null);
    arbeitseinsatzList.setMulti(true);
    arbeitseinsatzList
        .setContextMenu(new ArbeitseinsatzMenu(arbeitseinsatzList));
    arbeitseinsatzList.addColumn("Nr", "id-int");
    arbeitseinsatzList.addColumn("Name", "mitglied");
    arbeitseinsatzList.addColumn("Datum", "datum",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    arbeitseinsatzList.addColumn("Stunden", "stunden",
        new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT));
    arbeitseinsatzList.addColumn("Bemerkung", "bemerkung");
    arbeitseinsatzList.setAction(
        new EditAction(ArbeitseinsatzDetailView.class, arbeitseinsatzList));
    VorZurueckControl.setObjektListe(null, null);
    return arbeitseinsatzList;
  }

  @Override
  protected void TabRefresh() throws ApplicationException
  {
    try
    {
      if (arbeitseinsatzList == null)
      {
        return;
      }
      arbeitseinsatzList.removeAll();
      DBIterator<Arbeitseinsatz> arbeitseinsaetze = Einstellungen
          .getList(Arbeitseinsatz.class, getFilter());
      while (arbeitseinsaetze.hasNext())
      {
        arbeitseinsatzList.addItem(arbeitseinsaetze.next());
      }
      arbeitseinsatzList.sort();
    }
    catch (RemoteException e1)
    {
      Logger.error("Fehler", e1);
    }
  }

  @Override
  protected String getTableTitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.ARBEITSEINSAETZE_TITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableSubtitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.ARBEITSEINSAETZE_SUBTITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableDateiname() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.ARBEITSEINSAETZE_DATEINAME,
        getFilterText(true));
  }

}
