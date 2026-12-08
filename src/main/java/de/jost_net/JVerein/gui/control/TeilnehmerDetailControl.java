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
import de.jost_net.JVerein.gui.input.VeranstaltungInput;
import de.jost_net.JVerein.gui.input.MitgliedInput;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.jost_net.JVerein.rmi.Teilnehmer;
import de.jost_net.JVerein.rmi.Mitglied;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class TeilnehmerDetailControl extends VorZurueckControl
    implements Savable
{

  private Input veranstaltung;

  private Input mitglied;

  private Input kommentar = null;

  private Teilnehmer teilnehmer = null;

  public TeilnehmerDetailControl(AbstractView view)
  {
    super(view);
  }

  public Teilnehmer getTeilnehmer()
  {
    if (teilnehmer != null)
    {
      return teilnehmer;
    }
    teilnehmer = (Teilnehmer) getCurrentObject();
    return teilnehmer;
  }

  public Input getMitglied() throws RemoteException
  {
    if (mitglied != null)
    {
      return mitglied;
    }

    if (getTeilnehmer().getMitglied() != null)
    {
      Mitglied[] mitgliedArray = { getTeilnehmer().getMitglied() };
      mitglied = new SelectInput(mitgliedArray, getTeilnehmer().getMitglied());
      mitglied.setEnabled(false);
    }
    else
    {
      mitglied = new MitgliedInput().getMitgliedInput(mitglied, null,
          (Integer) Einstellungen.getEinstellung(Property.MITGLIEDAUSWAHL));
    }
    mitglied.setMandatory(true);
    return mitglied;
  }

  public Input getVeranstaltung() throws RemoteException
  {
    if (veranstaltung != null)
    {
      return veranstaltung;
    }

    veranstaltung = new VeranstaltungInput().getVeranstaltungInput(
        veranstaltung, getTeilnehmer().getVeranstaltung(),
        (Integer) Einstellungen.getEinstellung(Property.VERANSTALTUNGAUSWAHL));

    veranstaltung.setMandatory(true);
    return veranstaltung;
  }

  public Input getKommentar() throws RemoteException
  {
    if (kommentar != null)
    {
      return kommentar;
    }
    kommentar = new TextInput(getTeilnehmer().getKommentar(), 50);
    return kommentar;
  }

  @Override
  public JVereinDBObject prepareStore() throws RemoteException
  {
    Teilnehmer teilnehmer = getTeilnehmer();

    teilnehmer.setKommentar((String) getKommentar().getValue());
    if (getVeranstaltung().getValue() != null)
    {
      teilnehmer.setVeranstaltung(Long
          .valueOf(((Veranstaltung) getVeranstaltung().getValue()).getID()));
    }
    if (teilnehmer.isNewObject())
    {
      if (getMitglied().getValue() != null)
      {
        teilnehmer.setMitglied(
            Integer.valueOf(((Mitglied) getMitglied().getValue()).getID()));
      }
    }
    return teilnehmer;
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
      String fehler = "Fehler beim Speichern des Teilnehmers";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler, e);
    }
  }

}
