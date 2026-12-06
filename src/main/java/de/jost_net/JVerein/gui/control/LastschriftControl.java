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
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.formatter.IBANFormatter;
import de.jost_net.JVerein.gui.formatter.PersonenartFormatter;
import de.jost_net.JVerein.gui.formatter.StaatFormatter;
import de.jost_net.JVerein.gui.menu.LastschriftMenu;
import de.jost_net.JVerein.gui.parts.BetragSummaryTablePart;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.LastschriftDetailView;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.formatter.CurrencyFormatter;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.jameica.gui.parts.Column;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class LastschriftControl extends FilterControl
{

  private BetragSummaryTablePart lastschriftList;

  public LastschriftControl(AbstractView view)
  {
    super(view);
  }

  @Override
  public JVereinTablePart getTablePart()
      throws RemoteException, ApplicationException
  {
    if (lastschriftList != null)
    {
      return lastschriftList;
    }
    lastschriftList = new BetragSummaryTablePart(
        Einstellungen.getList(Lastschrift.class, getFilter()), null);
    lastschriftList.addColumn("Nr", "id-int");
    lastschriftList.addColumn(getAbgeschlossenColumn(), false);
    lastschriftList.addColumn("Versanddatum", "versanddatum",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    lastschriftList.addColumn("Abrechnungslauf", "abrechnungslauf");
    lastschriftList.addColumn(new Column("mitglied", "Mitglied"), false);
    lastschriftList.addColumn(
        new Column("personenart", "Personenart", new PersonenartFormatter()),
        false);
    lastschriftList.addColumn(new Column("anrede", "Anrede"), false);
    lastschriftList.addColumn(new Column("titel", "Titel"), false);
    lastschriftList.addColumn("Name", "name");
    lastschriftList.addColumn("Vorname", "vorname");
    lastschriftList.addColumn(
        new Column("adressierungszusatz", "Adressierungszusatz"), false);
    lastschriftList.addColumn(new Column("strasse", "Straße"), false);
    lastschriftList.addColumn(new Column("plz", "PLZ"), false);
    lastschriftList.addColumn(new Column("ort", "Ort"), false);
    try
    {
      if ((Boolean) Einstellungen.getEinstellung(Property.AUSLANDSADRESSEN))
      {
        lastschriftList.addColumn(new Column("staat", "Staat",
            new StaatFormatter(), false, Column.ALIGN_LEFT), false);
      }
    }
    catch (RemoteException ignore)
    {
    }
    lastschriftList.addColumn(new Column("geschlecht", "Geschlecht"), false);
    lastschriftList.addColumn("Email", "email");
    lastschriftList.addColumn("Zweck", "verwendungszweck");
    lastschriftList.addColumn("Betrag", "betrag",
        new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT));
    lastschriftList.addColumn("Fälligkeit", "faelligkeit",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    lastschriftList.addColumn(new Column("bic", "BIC"), false);
    lastschriftList.addColumn("IBAN", "iban", new IBANFormatter());
    lastschriftList.addColumn("Mandatid", "mandatid");
    lastschriftList.addColumn("Mandatdatum", "mandatdatum",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    lastschriftList.setContextMenu(new LastschriftMenu(lastschriftList));
    lastschriftList.setMulti(true);
    lastschriftList.setAction(
        new EditAction(LastschriftDetailView.class, lastschriftList));
    VorZurueckControl.setObjektListe(null, null);
    return lastschriftList;
  }

  @Override
  protected void TabRefresh() throws ApplicationException
  {
    if (lastschriftList == null)
    {
      return;
    }
    try
    {
      lastschriftList.removeAll();
      DBIterator<Lastschrift> lastschriften = Einstellungen
          .getList(Lastschrift.class, getFilter());
      while (lastschriften.hasNext())
      {
        lastschriftList.addItem(lastschriften.next());
      }
      lastschriftList.sort();
    }
    catch (RemoteException e1)
    {
      Logger.error("Fehler", e1);
    }
  }

  @Override
  protected String getTableTitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.LASTSCHRIFTEN_TITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableSubtitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.LASTSCHRIFTEN_SUBTITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableDateiname() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.LASTSCHRIFTEN_DATEINAME,
        getFilterText(true));
  }
}
