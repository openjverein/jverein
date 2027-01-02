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
package de.jost_net.JVerein.gui.view;

import de.jost_net.JVerein.gui.control.UeberweisungDetailControl;
import de.jost_net.JVerein.gui.parts.ButtonAreaRtoL;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.util.ColumnLayout;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.SimpleContainer;

public class UeberweisungDetailView extends AbstractView
{
  private UeberweisungDetailControl control;

  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Überweisung");

    control = new UeberweisungDetailControl(this);

    LabelGroup group = new LabelGroup(getParent(), "Daten der Überweisung");
    ColumnLayout cl = new ColumnLayout(group.getComposite(), 1);

    SimpleContainer left = new SimpleContainer(cl.getComposite());
    left.addInput(control.getMitglied());
    left.addInput(control.getKontoinhaber());
    left.addInput(control.getVZweck());
    left.addInput(control.getIBAN());
    left.addInput(control.getBIC());
    left.addInput(control.getBetrag());
    left.addInput(control.getFaelligkeit());

    ButtonAreaRtoL buttons = new ButtonAreaRtoL();
    buttons.addButton(new HelpButton(DokumentationUtil.UEBERWEISUNG));
    buttons.addButton(control.getZurueckButton());
    buttons.addButton(control.getInfoButton());
    buttons.addButton(control.getVorButton());
    buttons.paint(this.getParent());
  }
}
