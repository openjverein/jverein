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
import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog.ExportArt;
import de.jost_net.JVerein.gui.parts.ButtonAreaRtoL;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.gui.parts.SaveButton;
import de.jost_net.JVerein.gui.parts.SaveNeuButton;
import de.jost_net.JVerein.server.VeranstaltungsartImpl;

import org.eclipse.swt.layout.GridLayout;

import de.jost_net.JVerein.gui.control.VeranstaltungDetailControl;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.ColumnLayout;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.SimpleContainer;

public class VeranstaltungDetailView extends AbstractDetailView
{
  private VeranstaltungDetailControl control;

  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Veranstaltung");
    control = new VeranstaltungDetailControl(this);

    LabelGroup group = new LabelGroup(getParent(), "Veranstaltung");
    ColumnLayout cl = new ColumnLayout(group.getComposite(), 3);

    SimpleContainer left = new SimpleContainer(cl.getComposite());
    if (VeranstaltungsartImpl.existierenArten())
    {
      left.addLabelPair("Art", control.getArt());
    }
    left.addLabelPair("Bezeichnung", control.getBezeichnung());
    left.addLabelPair("Betrag", control.getBetrag());

    SimpleContainer middle = new SimpleContainer(cl.getComposite());
    middle.addLabelPair("Veranstalter", control.getVeranstalter());
    middle.addLabelPair("Kommentar", control.getKommentar());

    SimpleContainer right = new SimpleContainer(cl.getComposite());
    right.addLabelPair("Von", control.getVon());
    right.addLabelPair("Bis", control.getBis());

    LabelGroup grBuchungen = new LabelGroup(getParent(), "Teilnehmer", true);
    grBuchungen.getComposite().setLayout(new GridLayout(1, false));
    ButtonArea buttonslehrg = new ButtonArea();
    buttonslehrg.addButton(control.getTeilnehmerNeuButton());
    buttonslehrg.addButton(control.getNichtMitgliedErzeugenButton());
    buttonslehrg.paint(grBuchungen.getComposite());

    grBuchungen.addPart(control.getTablePart());

    ButtonAreaRtoL buttons = new ButtonAreaRtoL();
    buttons.addButton(new HelpButton(DokumentationUtil.VERANSTALTUNG));
    buttons.addButton(control.getZurueckButton());
    buttons.addButton(control.getInfoButton());
    buttons.addButton(control.getVorButton());
    buttons.addButton(new SaveButton(control));
    buttons.addButton(new SaveNeuButton(control));
    buttons.paint(this.getParent());

    GUI.getView().addPanelButton(control.exportButton(ExportArt.PDF));
    GUI.getView().addPanelButton(control.exportButton(ExportArt.CSV));
    GUI.getView().addPanelButton(control.getSpaltenPanelButton());
  }

  @Override
  protected Savable getControl()
  {
    return control;
  }
}
