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
package de.jost_net.JVerein.gui.view;

import de.jost_net.JVerein.gui.action.StartViewAction;
import de.jost_net.JVerein.gui.control.SpendenbescheinigungControl;
import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog.ExportArt;
import de.jost_net.JVerein.gui.parts.ExportButton;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.gui.parts.ToolTipButton;
import de.jost_net.JVerein.keys.Filter;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.ColumnLayout;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.SimpleContainer;

public class SpendenbescheinigungListeView extends AbstractView
{

  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Spendenbescheinigungen");

    SpendenbescheinigungControl control = new SpendenbescheinigungControl(this);
    control.init("spendenliste.");

    LabelGroup group = new LabelGroup(getParent(), "Filter");
    ColumnLayout cl = new ColumnLayout(group.getComposite(), 3);

    SimpleContainer left = new SimpleContainer(cl.getComposite());
    left.addInput(control.getFilterInput(Filter.ZEILE2));
    left.addInput(control.getFilterInput(Filter.MAIL));
    left.addInput(control.getFilterInput(Filter.VERSAND));

    SimpleContainer middle = new SimpleContainer(cl.getComposite());
    Input von = control.getFilterInput(Filter.DATUM_BESCHEINIGUNG_VON);
    middle.addInput(von);
    Input bis = control.getFilterInput(Filter.DATUM_BESCHEINIGUNG_BIS);
    middle.addInput(bis);
    middle.addInput(control.getFilterInput(Filter.SPENDENART));

    SimpleContainer right = new SimpleContainer(cl.getComposite());
    Input spendeVon = control.getFilterInput(Filter.DATUM_SPENDE_VON);
    right.addInput(spendeVon);
    Input spendeBis = control.getFilterInput(Filter.DATUM_SPENDE_BIS);
    right.addInput(spendeBis);

    ButtonArea fbuttons = new ButtonArea();
    ToolTipButton zurueck1 = control.getZurueckButton(von, bis);
    fbuttons.addButton(zurueck1);
    ToolTipButton vor1 = control.getVorButton(von, bis);
    fbuttons.addButton(vor1);
    ToolTipButton zurueck2 = control.getZurueckButton(spendeVon, spendeBis);
    fbuttons.addButton(zurueck2);
    ToolTipButton vor2 = control.getVorButton(spendeVon, spendeBis);
    fbuttons.addButton(vor2);
    fbuttons.addButton(control.getProfileButton(this));
    fbuttons.addButton(control.getResetButton());
    fbuttons.addButton(control.getSuchenButton());
    group.addButtonArea(fbuttons);
    zurueck1.setToolTipText("Bescheinigung Datumsbereich zurück");
    vor1.setToolTipText("Bescheinigung Datumsbereich vowärts");
    zurueck2.setToolTipText("Spende Datumsbereich zurück");
    vor2.setToolTipText("Spende Datumsbereich vowärts");

    control.getTablePart().paint(this.getParent());

    ButtonArea buttons = new ButtonArea();
    buttons.addButton(new HelpButton(DokumentationUtil.SPENDENBESCHEINIGUNG));
    buttons.addButton(
        new ExportButton(DokumentationUtil.SPENDENBESCHEINIGUNG, control));
    buttons.addButton("Neu (automatisch)",
        new StartViewAction(SpendenbescheinigungAutoNeuView.class), null, false,
        "document-new.png");
    buttons.paint(this.getParent());

    GUI.getView().addPanelButton(control.exportButton(ExportArt.PDF));
    GUI.getView().addPanelButton(control.exportButton(ExportArt.CSV));
    GUI.getView().addPanelButton(control.getSpaltenPanelButton());
  }
}
