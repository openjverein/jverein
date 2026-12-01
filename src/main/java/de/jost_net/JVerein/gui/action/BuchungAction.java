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
import java.util.LinkedList;
import java.util.List;

import de.jost_net.JVerein.gui.control.VorZurueckControl;
import de.jost_net.JVerein.gui.view.BuchungDetailView;
import de.jost_net.JVerein.gui.view.SplitbuchungDetailView;
import de.jost_net.JVerein.keys.SplitbuchungTyp;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.server.BuchungImpl;
import de.jost_net.JVerein.server.SplitBuchung;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.parts.TablePart;
import de.willuhn.util.ApplicationException;

public class BuchungAction implements Action
{
  private boolean splitbuchung;

  private TablePart part = null;

  public BuchungAction(boolean splitbuchung)
  {
    this.splitbuchung = splitbuchung;
  }

  public BuchungAction(boolean splitbuchung, TablePart buchungsList)
  {
    this.splitbuchung = splitbuchung;
    this.part = buchungsList;
  }

  @SuppressWarnings("unchecked")
  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    Buchung b = null;

    if (context != null && (context instanceof Buchung))
    {
      b = (Buchung) context;
    }
    else
    {
      throw new ApplicationException("Keine Buchung ausgewählt");
    }
    try
    {
      if (part != null && (b.getSplitTyp() == null
          || b.getSplitTyp() == SplitbuchungTyp.SPLIT))
      {
        try
        {
          LinkedList<Long> objektListe = new LinkedList<>();
          for (Buchung bu : (List<Buchung>) part.getItems(false))
          {
            objektListe.add(Long.valueOf(bu.getID()));
          }
          VorZurueckControl.setObjektListe(BuchungImpl.class, objektListe);
        }
        catch (NumberFormatException | RemoteException e)
        {
          //
        }
      }
      if ((splitbuchung || b.getSplitTyp() == null
          || b.getSplitTyp() == SplitbuchungTyp.SPLIT) && !b.isToDelete())
      {
        GUI.startView(BuchungDetailView.class.getName(), b);
      }
      else if (!b.isToDelete())
      {
        GUI.startView(SplitbuchungDetailView.class.getName(),
            new SplitBuchung(b));
      }
    }
    catch (RemoteException e)
    {
      throw new ApplicationException(e);
    }
  }
}
