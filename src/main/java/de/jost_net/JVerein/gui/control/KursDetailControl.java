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
import de.jost_net.JVerein.gui.action.LehrgangsteilnehmerMitgliedNeuAction;
import de.jost_net.JVerein.gui.action.LehrgangsteilnehmerNeuAction;
import de.jost_net.JVerein.gui.input.BigDecimalInput;
import de.jost_net.JVerein.gui.menu.LehrgangsmitgliederMenu;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.LehrgangsteilnehmerDetailView;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Kurs;
import de.jost_net.JVerein.rmi.Kursteilnehmer;
import de.jost_net.JVerein.rmi.Lehrgang;
import de.jost_net.JVerein.rmi.Lehrgangsart;
import de.jost_net.JVerein.rmi.Lehrgangsteilnehmer;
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

public class KursDetailControl extends VorZurueckControl implements Savable
{

  private DateInput von = null;

  private DateInput bis = null;

  private TextInput veranstalter = null;

  private Kurs kurs = null;

  private TextInput bezeichnung;

  private BigDecimalInput betrag;

  private JVereinTablePart mitgliederList;

  public KursDetailControl(AbstractView view)
  {
    super(view);
  }

  public Kurs getKurs()
  {
    if (kurs != null)
    {
      return kurs;
    }
    kurs = (Kurs) getCurrentObject();
    return kurs;
  }

  public DateInput getVon() throws RemoteException
  {
    if (von != null)
    {
      return von;
    }

    Date d = getKurs().getVon();

    this.von = new DateInput(d, new JVDateFormatTTMMJJJJ());
    this.von.setTitle("Datum");
    this.von.setText("Bitte Start-Datum wählen");
    von.setMandatory(true);
    return von;
  }

  public DateInput getBis() throws RemoteException
  {
    if (bis != null)
    {
      return bis;
    }

    Date d = getKurs().getBis();

    this.bis = new DateInput(d, new JVDateFormatTTMMJJJJ());
    this.bis.setTitle("Datum");
    this.bis.setText("Bitte Ende-Datum wählen");
    return bis;
  }

  public Input getVeranstalter() throws RemoteException
  {
    if (veranstalter != null)
    {
      return veranstalter;
    }
    veranstalter = new TextInput(getKurs().getVeranstalter(), 50);
    return veranstalter;
  }

  public TextInput getBezeichnung() throws RemoteException
  {
    if (bezeichnung != null)
    {
      return bezeichnung;
    }
    bezeichnung = new TextInput(getKurs().getBezeichnung(), 30);
    bezeichnung.setMandatory(true);
    return bezeichnung;
  }

  public BigDecimalInput getBetrag() throws RemoteException
  {
    if (betrag != null)
    {
      return betrag;
    }
    betrag = new BigDecimalInput(getKurs().getBetrag(),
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
        new EditAction(KursteilnehmerDetailView.class));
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
    mitgliederList.addColumn("Ergebnis", "ergebnis");

    mitgliederList.setMulti(true);
    mitgliederList.setContextMenu(new KursteilnehmerMenu(this));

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
      DBIterator<Kursteilnehmer> it = getIterator();
      mitgliederList.removeAll();
      while (it.hasNext())
      {
        mitgliederList.addItem(it.next());
      }
      mitgliederList.sort();
    }
    catch (RemoteException e1)
    {
      Logger.error("Fehler", e1);
    }
  }

  public DBIterator<Kursteilnehmer> getIterator() throws RemoteException
  {
    DBIterator<Kursteilnehmer> it = Einstellungen.getDBService()
        .createList(Kursteilnehmer.class);
    it.addFilter("kurs = ?", getKurs().getID());
    return it;
  }

  public Button getKursteilnehmerNeuButton()
  {
    return new Button("Neu", new KursteilnehmerNeuAction(this), null, false,
        "document-new.png");
  }

  public Button getNichtMitgliedErzeugenButton()
  {
    return new Button("Neues Nicht-Mitglied anlegen",
        new KurssteilnehmerMitgliedNeuAction(this), null, false,
        "document-new.png");
  }

  @Override
  public JVereinDBObject prepareStore() throws RemoteException
  {
    Kurs kurs = getKurs();

    kurs.setBezeichnung((String) getBezeichnung().getValue());
    kurs.setVon((Date) getVon().getValue());
    kurs.setBis((Date) getBis().getValue());
    kurs.setVeranstalter((String) getVeranstalter().getValue());
    kurs.setBetrag((BigDecimal) getBetrag().getValue());
    return kurs;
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
      String fehler = "Fehler bei speichern des Kurses";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler, e);
    }
  }

  @Override
  protected String getTableTitle()
  {
    return VorlageUtil.getName(VorlageTyp.KURS_TEILNEHMER_TITEL, getKurs());
  }

  @Override
  protected String getTableSubtitle()
  {
    return VorlageUtil.getName(VorlageTyp.KURS_TEILNEHMER_SUBTITEL, getKurs());
  }

  @Override
  protected String getTableDateiname()
  {
    return VorlageUtil.getName(VorlageTyp.KURS_TEILNEHMER_DATEINAME, getKurs());
  }
}
