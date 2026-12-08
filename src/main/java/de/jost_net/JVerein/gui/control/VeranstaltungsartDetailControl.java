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
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Veranstaltungsart;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class VeranstaltungsartDetailControl extends VorZurueckControl
    implements Savable
{

  private TextInput bezeichnung;

  private Veranstaltungsart veranstaltungsart;

  public VeranstaltungsartDetailControl(AbstractView view)
  {
    super(view);
  }

  private Veranstaltungsart getVeranstaltungsart()
  {
    if (veranstaltungsart != null)
    {
      return veranstaltungsart;
    }
    veranstaltungsart = (Veranstaltungsart) getCurrentObject();
    return veranstaltungsart;
  }

  public TextInput getBezeichnung(boolean withFocus) throws RemoteException
  {
    if (bezeichnung != null)
    {
      return bezeichnung;
    }
    bezeichnung = new TextInput(getVeranstaltungsart().getBezeichnung(), 50);
    if (withFocus)
    {
      bezeichnung.focus();
    }
    bezeichnung.setMandatory(true);
    return bezeichnung;
  }

  @Override
  public JVereinDBObject prepareStore() throws RemoteException
  {
    Veranstaltungsart art = getVeranstaltungsart();
    art.setBezeichnung((String) getBezeichnung(false).getValue());
    return art;
  }

  /**
   * This method stores the project using the current values.
   * 
   * @throws ApplicationException
   */
  @Override
  public void handleStore() throws ApplicationException
  {
    try
    {
      prepareStore().store();
    }
    catch (RemoteException e)
    {
      String fehler = "Fehler beim Speichern der Veranstaltungsart";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler, e);
    }
  }

}
