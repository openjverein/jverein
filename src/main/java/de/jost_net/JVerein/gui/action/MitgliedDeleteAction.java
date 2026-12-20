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
package de.jost_net.JVerein.gui.action;

import java.rmi.RemoteException;
import org.eclipse.swt.graphics.Image;

import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.willuhn.jameica.gui.util.SWTUtil;
import de.willuhn.util.ApplicationException;

/**
 * Loeschen eines Mitgliedes.
 */
public class MitgliedDeleteAction extends DeleteAction
{
  @Override
  protected String getText(JVereinDBObject object[])
      throws RemoteException, ApplicationException
  {
    if (object == null || object.length == 0
        || !(object[0] instanceof Mitglied))
    {
      throw new ApplicationException("Kein Mitglied ausgewählt");
    }

    return String.format("Wollen Sie %d %s wirklich löschen?", object.length,
        (object.length == 1 ? name : namen)) + "\nDies löscht auch alle "
        + namen + " bezogenen Daten wie" + "\nz.B. Sollbuchungen, Mails etc."
        + "\nDiese Daten können nicht wieder hergestellt werden!";
  }

  @Override
  protected Image getImage()
  {
    return SWTUtil.getImage("dialog-warning-large.png");
  }
}
