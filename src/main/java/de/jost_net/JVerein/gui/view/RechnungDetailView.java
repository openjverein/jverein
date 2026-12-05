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

import de.jost_net.JVerein.gui.control.RechnungDetailControl;
import de.jost_net.JVerein.gui.control.Savable;
import de.jost_net.JVerein.gui.parts.ButtonAreaRtoL;
import de.jost_net.JVerein.gui.parts.ButtonRtoL;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.gui.parts.SaveButton;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.util.ColumnLayout;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.ScrolledContainer;
import de.willuhn.jameica.gui.util.SimpleContainer;

public class RechnungDetailView extends AbstractDetailView
{

  RechnungDetailControl control;

  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Rechnungen");

    control = new RechnungDetailControl(this);

    ScrolledContainer scrolled = new ScrolledContainer(getParent(), 1);

    ColumnLayout cl = new ColumnLayout(scrolled.getComposite(), 3);
    SimpleContainer left = new SimpleContainer(cl.getComposite());

    left.addInput(control.getNummer());
    left.addInput(control.getRechnungsdatum());
    left.addInput(control.getFaelligkeit());
    left.addInput(control.getMitglied());
    left.addInput(control.getZahler());
    left.addInput(control.getBetrag());
    left.addInput(control.getPersonenart());
    left.addInput(control.getGeschlecht());
    left.addInput(control.getRechnungFormular());
    left.addInput(control.getVersanddatum());

    SimpleContainer middle = new SimpleContainer(cl.getComposite());
    middle.addInput(control.getAnrede());
    middle.addInput(control.getTitel());
    middle.addInput(control.getName());
    middle.addInput(control.getVorname());
    middle.addInput(control.getStrasse());
    middle.addInput(control.getAdressierungszusatz());
    middle.addInput(control.getPlz());
    middle.addInput(control.getOrt());
    middle.addInput(control.getStaat());

    SimpleContainer right = new SimpleContainer(cl.getComposite());
    right.addInput(control.getIban());
    right.addInput(control.getBic());
    right.addInput(control.getMandatdatum());
    right.addInput(control.getMandatid());
    right.addInput(control.getZahlungsweg());
    right.addInput(control.getLeitwegID());
    right.addInput(control.getKommentar());
    right.addInput(control.getRechnungstext());
    right.addInput(control.getErstattungsbetrag());

    LabelGroup cont = new LabelGroup(scrolled.getComposite(),
        "Rechnungspositionen", true);
    cont.addPart(control.getTablePart());

    // Mit Rechnungen ist auch Dokumentenspeicherung aktiv
    control.getBelegPart().paint(scrolled.getComposite());

    ButtonAreaRtoL buttons = new ButtonAreaRtoL();
    buttons.addButton(new HelpButton(DokumentationUtil.RECHNUNG));
    buttons.addButton(control.getZurueckButton());
    buttons.addButton(control.getInfoButton());
    buttons.addButton(control.getVorButton());
    buttons.addButton(control.getRechnungDruckUndMailButton());
    buttons.addButton(control.getMahnungDruckUndMailButton());
    ButtonRtoL belegButton = control.getBelegButton();
    if (belegButton != null)
    {
      buttons.addButton(control.getBelegButton());
    }
    buttons.addButton(new SaveButton(control));
    buttons.paint(this.getParent());

    GUI.getView().addPanelButton(control.getDetailSpaltenPanelButton());
  }

  @Override
  protected Savable getControl()
  {
    return control;
  }
}
