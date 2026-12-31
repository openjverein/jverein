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
package de.jost_net.JVerein.gui.menu;

import java.rmi.RemoteException;

import de.jost_net.JVerein.gui.action.AbrechnungslaufDetailAction;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.action.MitgliedDetailAction;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.UeberweisungDetailView;
import de.jost_net.JVerein.rmi.Ueberweisung;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.parts.CheckedSingleContextMenuItem;
import de.willuhn.jameica.gui.parts.ContextMenu;
import de.willuhn.jameica.gui.parts.ContextMenuItem;
import de.willuhn.logging.Logger;

/**
 * Kontext-Menu zu den Lastschriften
 */
public class UeberweisungMenu extends ContextMenu
{

  /**
   * Erzeugt ein Kontext-Menu fuer die Liste der Überweisungen.
   */
  public UeberweisungMenu(JVereinTablePart part)
  {
    addItem(new CheckedSingleContextMenuItem("Anzeigen",
        new EditAction(UeberweisungDetailView.class, part),
        "text-x-generic.png"));
    addItem(new DeleteMenueItem());
    addItem(ContextMenuItem.SEPARATOR);
    addItem(new MitgliedAnzeigenMenuItem("Mitglied anzeigen",
        new MitgliedDetailAction(), "user-friends.png"));
    if (part != null)
    {
      addItem(new CheckedSingleContextMenuItem("Abrechnungslauf anzeigen",
          new AbrechnungslaufDetailAction(), "calculator.png"));
    }
  }

  private static class MitgliedAnzeigenMenuItem
      extends CheckedSingleContextMenuItem
  {
    private MitgliedAnzeigenMenuItem(String text, Action action, String icon)
    {
      super(text, action, icon);
    }

    @Override
    public boolean isEnabledFor(Object o)
    {
      if (o instanceof Ueberweisung)
      {
        Ueberweisung ueb = (Ueberweisung) o;
        try
        {
          return ueb.getMitglied() != null;
        }
        catch (RemoteException e)
        {
          Logger.error("Fehler", e);
        }
      }
      return false;
    }
  }
}
