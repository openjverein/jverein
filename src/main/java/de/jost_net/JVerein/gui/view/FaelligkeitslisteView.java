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
package de.jost_net.JVerein.gui.view;

import de.jost_net.JVerein.gui.control.FaelligkeitslisteControl;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.util.SimpleContainer;

public class FaelligkeitslisteView extends AbstractView
{

  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Fälligkeitsliste");

    final FaelligkeitslisteControl control = new FaelligkeitslisteControl(
        this);

    SimpleContainer cont = new SimpleContainer(getParent());
    cont.addText(control.getZusammenfassung(), true);
    cont.addText(
        "Ausgegraute Zusatzbeträge sind von Hand zu klären, siehe Spalte Hinweis.",
        true);

    control.getTablePart().paint(this.getParent());
  }
}
