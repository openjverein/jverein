/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not,
 * see <http://www.gnu.org/licenses/>.
 *
 **********************************************************************/
package de.jost_net.JVerein.gui.menu;

import de.jost_net.JVerein.gui.action.MitgliedDetailAction;
import de.jost_net.JVerein.gui.view.ZusatzbetragDetailView;
import de.jost_net.JVerein.util.FaelligerPosten;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.parts.CheckedSingleContextMenuItem;
import de.willuhn.jameica.gui.parts.ContextMenu;

/**
 * Kontext-Menu zur Fälligkeitsliste.
 */
public class FaelligkeitslisteMenu extends ContextMenu
{
  public FaelligkeitslisteMenu()
  {
    addItem(new CheckedSingleContextMenuItem("Zusatzbetrag bearbeiten",
        context -> GUI.startView(ZusatzbetragDetailView.class,
            ((FaelligerPosten) context).getZusatzbetrag()),
        "text-x-generic.png"));
    addItem(new CheckedSingleContextMenuItem("Mitglied anzeigen",
        context -> new MitgliedDetailAction()
            .handleAction(((FaelligerPosten) context).getMitglied()),
        "user-friends.png"));
    addItem(new CheckedSingleContextMenuItem("Zahler anzeigen",
        context -> new MitgliedDetailAction()
            .handleAction(((FaelligerPosten) context).getZahler()),
        "user-friends.png"));
  }
}
