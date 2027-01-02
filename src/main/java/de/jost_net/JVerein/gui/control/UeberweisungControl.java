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
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.formatter.IBANFormatter;
import de.jost_net.JVerein.gui.formatter.PersonenartFormatter;
import de.jost_net.JVerein.gui.formatter.StaatFormatter;
import de.jost_net.JVerein.gui.menu.UeberweisungMenu;
import de.jost_net.JVerein.gui.parts.BetragSummaryTablePart;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.UeberweisungDetailView;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Ueberweisung;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.formatter.CurrencyFormatter;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.jameica.gui.parts.Column;
import de.willuhn.util.ApplicationException;

public class UeberweisungControl extends FilterControl
{

  private BetragSummaryTablePart ueberweisungList;

  public UeberweisungControl(AbstractView view)
  {
    super(view, Ueberweisung.class);
  }

  @Override
  public JVereinTablePart getTablePart()
      throws RemoteException, ApplicationException
  {
    if (ueberweisungList != null)
    {
      return ueberweisungList;
    }
    ueberweisungList = new BetragSummaryTablePart(
        Einstellungen.getList(Ueberweisung.class, getFilter()), null);
    ueberweisungList.addColumn("Nr", "id-int");
    ueberweisungList.addColumn(getAbgeschlossenColumn(), false);
    ueberweisungList.addColumn("Abrechnungslauf", "abrechnungslauf");
    ueberweisungList.addColumn(new Column("mitglied", "Mitglied"), false);
    ueberweisungList.addColumn(new Column("kontoinhaber", "Kontoinhaber"),
        false);
    ueberweisungList.addColumn(new Column("mitglied.personenart", "Personenart",
        new PersonenartFormatter()), false);
    ueberweisungList.addColumn(new Column("mitglied.anrede", "Anrede"), false);
    ueberweisungList.addColumn(new Column("mitglied.titel", "Titel"), false);
    ueberweisungList.addColumn("Name", "mitglied.name");
    ueberweisungList.addColumn("Vorname", "mitglied.vorname");
    ueberweisungList.addColumn(
        new Column("mitglied.adressierungszusatz", "Adressierungszusatz"),
        false);
    ueberweisungList.addColumn(new Column("mitglied.strasse", "Straße"), false);
    ueberweisungList.addColumn(new Column("mitglied.plz", "PLZ"), false);
    ueberweisungList.addColumn(new Column("mitglied.ort", "Ort"), false);
    try
    {
      if ((Boolean) Einstellungen.getEinstellung(Property.AUSLANDSADRESSEN))
      {
        ueberweisungList.addColumn(new Column("mitglied.staat", "Staat",
            new StaatFormatter(), false, Column.ALIGN_LEFT), false);
      }
    }
    catch (RemoteException ignore)
    {
    }
    ueberweisungList.addColumn(new Column("mitglied.geschlecht", "Geschlecht"),
        false);
    ueberweisungList.addColumn("Email", "mitglied.email");
    ueberweisungList.addColumn("Zweck", "verwendungszweck");
    ueberweisungList.addColumn("Betrag", "betrag",
        new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT));
    ueberweisungList.addColumn("Fälligkeit", "faelligkeit",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    ueberweisungList.addColumn(new Column("bic", "BIC"), false);
    ueberweisungList.addColumn("IBAN", "iban", new IBANFormatter());
    ueberweisungList.setContextMenu(new UeberweisungMenu(ueberweisungList));
    ueberweisungList.setMulti(true);
    ueberweisungList.setAction(
        new EditAction(UeberweisungDetailView.class, ueberweisungList));
    VorZurueckControl.setObjektListe(null, null);
    return ueberweisungList;
  }

  @Override
  protected String getTableTitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.UEBERWEISUNGEN_TITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableSubtitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.UEBERWEISUNGEN_SUBTITEL,
        getFilterText(true));
  }

  @Override
  protected String getTableDateiname() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.UEBERWEISUNGEN_DATEINAME,
        getFilterText(true));
  }
}
