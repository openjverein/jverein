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
import de.jost_net.JVerein.gui.input.KursInput;
import de.jost_net.JVerein.gui.input.MitgliedInput;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Kurs;
import de.jost_net.JVerein.rmi.Kursteilnehmer;
import de.jost_net.JVerein.rmi.Mitglied;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class KursteilnehmerDetailControl extends VorZurueckControl
    implements Savable
{

  private Input kurs;

  private Input mitglied;

  private Input ergebnis = null;

  private Kursteilnehmer teilnehmer = null;

  public KursteilnehmerDetailControl(AbstractView view)
  {
    super(view);
  }

  public Kursteilnehmer getKursteilnehmer()
  {
    if (teilnehmer != null)
    {
      return teilnehmer;
    }
    teilnehmer = (Kursteilnehmer) getCurrentObject();
    return teilnehmer;
  }

  public Input getMitglied() throws RemoteException
  {
    if (mitglied != null)
    {
      return mitglied;
    }

    if (getKursteilnehmer().getMitglied() != null)
    {
      Mitglied[] mitgliedArray = { getKursteilnehmer().getMitglied() };
      mitglied = new SelectInput(mitgliedArray,
          getKursteilnehmer().getMitglied());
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

  public Input getKurs() throws RemoteException
  {
    if (kurs != null)
    {
      return kurs;
    }

    kurs = new KursInput().getKursInput(kurs, getKursteilnehmer().getKurs(),
        (Integer) Einstellungen.getEinstellung(Property.KURSAUSWAHL));

    kurs.setMandatory(true);
    return kurs;
  }

  public Input getErgebnis() throws RemoteException
  {
    if (ergebnis != null)
    {
      return ergebnis;
    }
    ergebnis = new TextInput(getKursteilnehmer().getErgebnis(), 50);
    return ergebnis;
  }

  @Override
  public JVereinDBObject prepareStore() throws RemoteException
  {
    Kursteilnehmer teilnehmer = getKursteilnehmer();

    teilnehmer.setErgebnis((String) getErgebnis().getValue());
    if (getKurs().getValue() != null)
    {
      teilnehmer.setKurs(Long.valueOf(((Kurs) getKurs().getValue()).getID()));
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
      String fehler = "Fehler bei speichern des Lehrgangsteilnehmers";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler, e);
    }
  }

}
