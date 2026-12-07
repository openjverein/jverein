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

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.action.ForderungAction;
import de.jost_net.JVerein.gui.action.MitgliedMailSendenAction;
import de.jost_net.JVerein.gui.action.StartViewAction;
import de.jost_net.JVerein.gui.action.VeranstaltungDeleteAction;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.FreiesFormularMailView;
import de.jost_net.JVerein.gui.view.VeranstaltungDetailView;
import de.jost_net.JVerein.keys.FormularArt;
import de.jost_net.JVerein.rmi.Formular;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.parts.CheckedContextMenuItem;
import de.willuhn.jameica.gui.parts.CheckedSingleContextMenuItem;
import de.willuhn.jameica.gui.parts.ContextMenu;
import de.willuhn.jameica.gui.parts.ContextMenuItem;

/**
 * Kontext-Menu zu den Veranstaltungen
 */
public class VeranstaltungMenu extends ContextMenu
{

  /**
   * Erzeugt ein Kontext-Menu fuer die Liste der Veranstaltungen
   * 
   * @throws RemoteException
   */
  public VeranstaltungMenu(JVereinTablePart part) throws RemoteException
  {
    addItem(new CheckedSingleContextMenuItem("Bearbeiten",
        new EditAction(VeranstaltungDetailView.class, part),
        "text-x-generic.png"));
    addItem(new DeleteMenueItem(new VeranstaltungDeleteAction()));

    addItem(ContextMenuItem.SEPARATOR);
    addItem(new CheckedContextMenuItem("Forderung erstellen",
        new ForderungAction(), "lastschrift.png"));
    addItem(new CheckedContextMenuItem("Mail senden",
        new MitgliedMailSendenAction(), "envelope-open.png"));

    DBIterator<Formular> it = Einstellungen.getDBService()
        .createList(Formular.class);
    it.addFilter("art = ?", FormularArt.FREIESFORMULAR.getKey());
    if (it.hasNext())
    {
      addItem(new CheckedContextMenuItem("Freie Formulare",
          new StartViewAction(FreiesFormularMailView.class, true),
          "document-print.png"));
    }
  }
}
