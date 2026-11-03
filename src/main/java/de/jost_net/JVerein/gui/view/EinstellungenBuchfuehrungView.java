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

import de.jost_net.JVerein.gui.control.EinstellungControl;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.gui.parts.SaveButton;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.ScrolledContainer;
import de.willuhn.jameica.gui.util.SimpleContainer;

public class EinstellungenBuchfuehrungView extends AbstractView
{

  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Einstellungen Buchführung");

    final EinstellungControl control = new EinstellungControl(this);

    ScrolledContainer cont = new ScrolledContainer(getParent(), 1);

    SimpleContainer container = new SimpleContainer(cont.getComposite());

    container.addLabelPair("Anlagen Restwert", control.getAfaRestwert());
    container.addLabelPair("Automatische Buchungsübernahme aus Hibiscus",
        control.getAutoBuchunguebernahme());
    container.addLabelPair(
        "Automatische Korrektur der Verwendungszwecke aus Hibiscus Buchungen",
        control.getAutomatischeBuchungskorrekturHibiscus());
    container.addLabelPair("Geprüft Markierung mit Hibiscus synchronisieren",
        control.getGeprueftSynchronisieren());
    container.addLabelPair(
        "Bei automatischem Splitten den "
            + "Verwendungszweck aus den Sollbuchungspositionen übernehmen",
        control.getSplitPositionZweck());

    LabelGroup group = new LabelGroup(cont.getComposite(),
        "Hinweis zu den steuerlichen Einstellungen\n"
            + "Diese Einstellungen gelten ab dem Geschäftsjahr 2026."
            + " Bereits gespeicherte Einstellungen früherer Geschäftsjahre bleiben unverändert.",
        true);
    group.addLabelPair("Beginn Geschäftsjahr (TT.MM.)",
        control.getBeginnGeschaeftsjahr());
    group.addLabelPair("Umsatzsteuer Support", control.getOptiert());
    group.addLabelPair("Umsatzsteuer Pflicht", control.getOptiertPflicht());
    group.addLabelPair("Steuer individuell pro Buchung setzen",
        control.getSteuerInBuchung());
    group.addLabelPair(
        "Keine feste Zuordnung von Buchungsklasse zu Buchungsart z.B. SKR 42",
        control.getFreieBuchungsklasse());

    ButtonArea buttons = new ButtonArea();
    buttons.addButton(
        new HelpButton(DokumentationUtil.EINSTELLUNGEN_BUCHFUEHRUNG));
    buttons.addButton(new SaveButton(o -> control.handleStoreBuchfuehrung()));
    buttons.paint(this.getParent());
  }
}
