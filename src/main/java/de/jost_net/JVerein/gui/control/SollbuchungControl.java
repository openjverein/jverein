/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe, Leonardo Mörlein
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
import java.util.List;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.Queries.SollbuchungQuery;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.menu.SollbuchungMenu;
import de.jost_net.JVerein.gui.parts.BetragSummaryTablePart;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.SollbuchungDetailView;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.formatter.CurrencyFormatter;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.jameica.gui.formatter.Formatter;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class SollbuchungControl extends FilterControl
{

  private BetragSummaryTablePart sollbuchungenList;

  private boolean umwandeln;

  public SollbuchungControl(AbstractView view)
  {
    super(view);
  }

  @Override
  public JVereinTablePart getTablePart() throws RemoteException
  {
    // dieser Aufruf wird nur für den Spalten-PanelButton gebraucht, da muss die
    // Tabelle schon existieren
    return sollbuchungenList;
  }

  public JVereinTablePart getTablePart(Action action, boolean umwandeln,
      boolean multi) throws RemoteException, ApplicationException
  {
    if (sollbuchungenList != null)
    {
      return sollbuchungenList;
    }
    this.umwandeln = umwandeln;
    List<Sollbuchung> sollbuchungen = getSollbuchungen();

    sollbuchungenList = new BetragSummaryTablePart(sollbuchungen, null);
    sollbuchungenList.addColumn("Nr", "id-int");
    sollbuchungenList.addColumn(getAbgeschlossenColumn(), false);
    sollbuchungenList.addColumn("Datum", Sollbuchung.DATUM,
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    sollbuchungenList.addColumn("Abrechnungslauf", Sollbuchung.ABRECHNUNGSLAUF);
    sollbuchungenList.addColumn("Mitglied", Sollbuchung.MITGLIED);
    sollbuchungenList.addColumn("Zahler", Sollbuchung.ZAHLER);
    sollbuchungenList.addColumn("Zweck", Sollbuchung.ZWECK1);
    sollbuchungenList.addColumn("Betrag", Sollbuchung.BETRAG,
        new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT));
    sollbuchungenList.addColumn("Zahlungsweg", Sollbuchung.ZAHLUNGSWEG,
        new Formatter()
        {
          @Override
          public String format(Object o)
          {
            return new Zahlungsweg((Integer) o).getText();
          }
        });
    sollbuchungenList.addColumn("Zahlungseingang", Sollbuchung.ISTSUMME,
        new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT));
    if ((Boolean) Einstellungen.getEinstellung(Property.RECHNUNGENANZEIGEN))
    {
      sollbuchungenList.addColumn("Rechnung", "rechnung.nummer");
    }
    sollbuchungenList.setMulti(multi);
    if (action == null)
    {
      sollbuchungenList.setContextMenu(new SollbuchungMenu(sollbuchungenList));
      sollbuchungenList.setAction(
          new EditAction(SollbuchungDetailView.class, sollbuchungenList));
      VorZurueckControl.setObjektListe(null, null);
    }
    else
    {
      sollbuchungenList.setAction(action);
    }

    return sollbuchungenList;
  }

  @Override
  protected void TabRefresh()
  {
    if (sollbuchungenList != null)
    {
      try
      {
        List<Sollbuchung> sollbuchungen = getSollbuchungen();
        sollbuchungenList.removeAll();
        for (Sollbuchung sollbuchung : sollbuchungen)
        {
          sollbuchungenList.addItem(sollbuchung);
        }
        sollbuchungenList.sort();
        sollbuchungenList.restoreState();
      }
      catch (RemoteException | ApplicationException e)
      {
        Logger.error("Fehler beim Refresh der Tabelle", e);
      }
    }
  }

  private List<Sollbuchung> getSollbuchungen()
      throws RemoteException, ApplicationException
  {
    if (umwandeln)
    {
      return new SollbuchungQuery(getFilter(), true, null).get();
    }
    return Einstellungen.getList(Sollbuchung.class, getFilter());
  }

  @Override
  protected String getTableTitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.SOLLBUCHUNGEN_TITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableSubtitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.SOLLBUCHUNGEN_SUBTITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableDateiname() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.SOLLBUCHUNGEN_DATEINAME,
        getFilterText(true));
  }

}
