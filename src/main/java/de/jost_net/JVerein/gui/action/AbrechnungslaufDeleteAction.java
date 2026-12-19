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

import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.util.AbrechnungslaufUtil;
import de.willuhn.util.ApplicationException;

/**
 * Löschen eines Abrechnungslaufes
 */
public class AbrechnungslaufDeleteAction extends DeleteAction
{
  @Override
  protected String getText(JVereinDBObject object[])
      throws RemoteException, ApplicationException
  {
    if (object == null || object.length == 0
        || !(object[0] instanceof Abrechnungslauf))
    {
      throw new ApplicationException("Kein Abrechnungslauf ausgewählt");
    }
    return AbrechnungslaufUtil.getLoeschabfrage((Abrechnungslauf) object[0],
        true);
  }

  @Override
  protected void doDelete(JVereinDBObject object, Integer selection)
      throws RemoteException, ApplicationException
  {
    if (!(object instanceof Abrechnungslauf))
    {
      return;
    }
    AbrechnungslaufUtil.loeschen((Abrechnungslauf) object, true);
  }

  @Override
  protected boolean supportsMulti()
  {
    // Multi Selection ist nicht geplant
    // Der Check oben ist für genau einen Abrechnungslauf
    return false;
  }
}
