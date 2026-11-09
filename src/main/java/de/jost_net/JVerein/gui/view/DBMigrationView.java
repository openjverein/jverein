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

import de.jost_net.JVerein.gui.parts.ButtonAreaRtoL;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.rmi.DBSupport;
import de.jost_net.JVerein.gui.control.DBControl;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.jameica.gui.util.LabelGroup;

public class DBMigrationView extends AbstractView
{
  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("DB Migration");

    DBControl control = new DBControl(this);

    LabelGroup top = new LabelGroup(getParent(), "Bestehende Datenbank");

    DBSupport db = control.getBestehendeDB();
    top.addLabelPair("Treiber", new TextInput(db.getJdbcDriver()));
    top.addLabelPair("Datenbank", new TextInput(db.getJdbcDatenbank()));
    top.addLabelPair("Server", new TextInput(db.getServer()));
    top.addLabelPair("Port", new TextInput(db.getJdbcPort()));
    top.addLabelPair("Benutzer", new TextInput(db.getJdbcUsername()));

    LabelGroup group = new LabelGroup(getParent(), "Neue Datenbank");
    group.addInput(control.getDBArt());
    group.addInput(control.getServer());
    group.addInput(control.getPort());
    group.addInput(control.getDatenbank());
    group.addInput(control.getBenutzer());
    group.addInput(control.getPasswort());

    ButtonAreaRtoL buttons = new ButtonAreaRtoL();
    // TODO Help Button
    buttons.addButton(new HelpButton(DokumentationUtil.ALLGEMEINES));
    buttons.addButton(control.getMigrateButton());
    buttons.paint(this.getParent());
  }
}
