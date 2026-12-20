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

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.Date;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.action.TeilnehmerMitgliedNeuAction;
import de.jost_net.JVerein.gui.action.TeilnehmerNeuAction;
import de.jost_net.JVerein.gui.input.BigDecimalInput;
import de.jost_net.JVerein.gui.menu.TeilnehmerMenu;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.TeilnehmerDetailView;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.jost_net.JVerein.rmi.Veranstaltungsart;
import de.jost_net.JVerein.rmi.Teilnehmer;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.pseudo.PseudoIterator;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.input.DateInput;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.jameica.gui.parts.Button;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class VeranstaltungDetailControl extends VorZurueckControl
    implements Savable
{

  private DateInput von = null;

  private DateInput bis = null;

  private TextInput veranstalter = null;

  private Veranstaltung veranstaltung = null;

  private TextInput bezeichnung;

  private TextInput kommentar;

  private BigDecimalInput betrag;

  private SelectInput art;

  private JVereinTablePart mitgliederList;

  public VeranstaltungDetailControl(AbstractView view)
  {
    super(view);
  }

  public Veranstaltung getVeranstaltung()
  {
    if (veranstaltung != null)
    {
      return veranstaltung;
    }
    veranstaltung = (Veranstaltung) getCurrentObject();
    return veranstaltung;
  }

  public SelectInput getArt() throws RemoteException
  {
    if (art != null)
    {
      return art;
    }
    DBIterator<Veranstaltungsart> it = Einstellungen.getDBService()
        .createList(Veranstaltungsart.class);
    it.setOrder("order by bezeichnung");
    art = new SelectInput(it != null ? PseudoIterator.asList(it) : null,
        getVeranstaltung().getArt());
    art.setPleaseChoose(" ");
    return art;
  }

  public DateInput getVon() throws RemoteException
  {
    if (von != null)
    {
      return von;
    }

    Date d = getVeranstaltung().getVon();

    von = new DateInput(d, new JVDateFormatTTMMJJJJ());
    von.setTitle("Datum");
    von.setText("Bitte Von Datum wählen");
    von.setMandatory(true);
    return von;
  }

  public DateInput getBis() throws RemoteException
  {
    if (bis != null)
    {
      return bis;
    }

    Date d = getVeranstaltung().getBis();

    bis = new DateInput(d, new JVDateFormatTTMMJJJJ());
    bis.setTitle("Datum");
    bis.setText("Bitte Bis Datum wählen");
    bis.setMandatory(true);
    return bis;
  }

  public Input getVeranstalter() throws RemoteException
  {
    if (veranstalter != null)
    {
      return veranstalter;
    }
    veranstalter = new TextInput(getVeranstaltung().getVeranstalter(), 50);
    return veranstalter;
  }

  public TextInput getBezeichnung() throws RemoteException
  {
    if (bezeichnung != null)
    {
      return bezeichnung;
    }
    bezeichnung = new TextInput(getVeranstaltung().getBezeichnung(), 50);
    bezeichnung.setMandatory(true);
    return bezeichnung;
  }

  public TextInput getKommentar() throws RemoteException
  {
    if (kommentar != null)
    {
      return kommentar;
    }
    kommentar = new TextInput(getVeranstaltung().getKommentar(), 50);
    return kommentar;
  }

  public BigDecimalInput getBetrag() throws RemoteException
  {
    if (betrag != null)
    {
      return betrag;
    }
    betrag = new BigDecimalInput(getVeranstaltung().getBetrag(),
        Einstellungen.BIGDECIMALFORMAT);
    return betrag;
  }

  @Override
  public JVereinTablePart getTablePart() throws RemoteException
  {
    if (mitgliederList != null)
    {
      return mitgliederList;
    }

    mitgliederList = new JVereinTablePart(PseudoIterator.asList(getIterator()),
        new EditAction(TeilnehmerDetailView.class));
    mitgliederList.setTableName("Mitglieder");
    mitgliederList.addColumn("Nr", "mitglied.id");
    mitgliederList.addColumn("Anrede", "mitglied.anrede");
    mitgliederList.addColumn("Titel", "mitglied.titel");
    mitgliederList.addColumn("Name", "mitglied.name");
    mitgliederList.addColumn("Vorname", "mitglied.vorname");
    mitgliederList.addColumn("Straße", "mitglied.strasse");
    mitgliederList.addColumn("Adressieringszusatz",
        "mitglied.adressieringszusatz");
    mitgliederList.addColumn("Ort", "mitglied.ort");
    mitgliederList.addColumn("Kommentar", "kommentar");

    mitgliederList.setMulti(true);
    mitgliederList.setContextMenu(new TeilnehmerMenu(mitgliederList));

    return mitgliederList;
  }

  public void refreshMitgliederList()
  {
    if (mitgliederList == null)
    {
      return;
    }
    try
    {
      DBIterator<Teilnehmer> it = getIterator();
      mitgliederList.removeAll();
      while (it.hasNext())
      {
        mitgliederList.addItem(it.next());
      }
      mitgliederList.sort();
      mitgliederList.restoreState();
    }
    catch (RemoteException e1)
    {
      Logger.error("Fehler", e1);
    }
  }

  public DBIterator<Teilnehmer> getIterator() throws RemoteException
  {
    DBIterator<Teilnehmer> it = Einstellungen.getDBService()
        .createList(Teilnehmer.class);
    it.addFilter("veranstaltung = ?", getVeranstaltung().getID());
    return it;
  }

  public Button getTeilnehmerNeuButton()
  {
    return new Button("Neu", new TeilnehmerNeuAction(this), null, false,
        "document-new.png");
  }

  public Button getNichtMitgliedErzeugenButton()
  {
    return new Button("Neues Nicht-Mitglied anlegen",
        new TeilnehmerMitgliedNeuAction(this), null, false, "document-new.png");
  }

  @Override
  public JVereinDBObject prepareStore() throws RemoteException
  {
    Veranstaltung veranstaltung = getVeranstaltung();
    if (art != null && art.getValue() != null)
    {
      veranstaltung.setArt(
          Long.valueOf(((Veranstaltungsart) getArt().getValue()).getID()));
    }
    else
    {
      veranstaltung.setArt(null);
    }
    veranstaltung.setBezeichnung((String) getBezeichnung().getValue());
    veranstaltung.setVon((Date) getVon().getValue());
    veranstaltung.setBis((Date) getBis().getValue());
    veranstaltung.setVeranstalter((String) getVeranstalter().getValue());
    veranstaltung.setKommentar((String) getKommentar().getValue());
    veranstaltung.setBetrag((BigDecimal) getBetrag().getValue());
    return veranstaltung;
  }

  @Override
  public void handleStore() throws ApplicationException
  {
    try
    {
      prepareStore().store();
    }
    catch (RemoteException e)
    {
      String fehler = "Fehler beim Speichern der Veranstaltung";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler, e);
    }
  }

  @Override
  protected String getTableTitle()
  {
    return VorlageUtil.getName(VorlageTyp.VERANSTALTUNG_TEILNEHMER_TITEL,
        getVeranstaltung());
  }

  @Override
  protected String getTableSubtitle()
  {
    return VorlageUtil.getName(VorlageTyp.VERANSTALTUNG_TEILNEHMER_SUBTITEL,
        getVeranstaltung());
  }

  @Override
  protected String getTableDateiname()
  {
    return VorlageUtil.getName(VorlageTyp.VERANSTALTUNG_TEILNEHMER_DATEINAME,
        getVeranstaltung());
  }
}
