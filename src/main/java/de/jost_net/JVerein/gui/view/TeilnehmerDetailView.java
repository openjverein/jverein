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

import de.jost_net.JVerein.gui.control.Savable;
import de.jost_net.JVerein.gui.parts.ButtonAreaRtoL;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.gui.parts.SaveButton;
import de.jost_net.JVerein.gui.parts.SaveNeuButton;
import de.jost_net.JVerein.gui.control.TeilnehmerDetailControl;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.util.LabelGroup;

public class TeilnehmerDetailView extends AbstractDetailView
{
  private TeilnehmerDetailControl control;

  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Teilnehmer");
    control = new TeilnehmerDetailControl(this);

    LabelGroup group = new LabelGroup(getParent(), "Teilnehmer");
    group.addLabelPair("Mitglied", control.getMitglied());
    group.addLabelPair("Veranstaltung", control.getVeranstaltung());
    group.addLabelPair("Kommentar", control.getKommentar());

    ButtonAreaRtoL buttons = new ButtonAreaRtoL();
    buttons.addButton(new HelpButton(DokumentationUtil.VERANSTALTUNG));
    buttons.addButton(new SaveButton(control));
    buttons.addButton(new SaveNeuButton(control));
    buttons.paint(this.getParent());
  }

  @Override
  protected Savable getControl()
  {
    return control;
  }
}
