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
import de.willuhn.jameica.gui.util.ScrolledContainer;

public class EinstellungenAbrechnungView extends AbstractView
{

  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Einstellungen Abrechnung");

    final EinstellungControl control = new EinstellungControl(this);

    ScrolledContainer cont = new ScrolledContainer(getParent());

    cont.addLabelPair("Beitragsmodell", control.getBeitragsmodel());
    cont.addInput(control.getZahlungsrhytmus());
    cont.addInput(control.getZahlungsweg());
    cont.addInput(control.getNMZahlungsweg());
    cont.addInput(control.getSEPADatumOffset());
    cont.addInput(control.getDefaultSEPALand());
    cont.addLabelPair("SEPA XML-Version - Überweisung",
        control.getCt1SepaVersion());
    cont.addLabelPair("SEPA XML-Version - Lastschrift",
        control.getSepaVersion());
    cont.addLabelPair("Verrechnungskonto für Lastschriften",
        control.getVerrechnungskonto());
    cont.addLabelPair("Arbeitsstunden Modell",
        control.getArbeitsstundenmodel());
    cont.addLabelPair("Altersstufen für gestaffelte Beiträge",
        control.getBeitragAltersgruppen());
    cont.addLabelPair("Zusatzbeträge auch für Ausgetretene abrechnen",
        control.getZusatzbetragAusgetretene());
    cont.addLabelPair("Keine Istbuchung bei Lastschriften erzeugen",
        control.getKeineIstbuchungBeiLastschrift());
    cont.addLabelPair("Zahler Namen bei Lastschrift Zweck voranstellen",
        control.getZahlerBeiLastschrift());
    cont.addLabelPair("Abrechnungslauf abschließen",
        control.getAbrlAbschliessen());
    cont.addSeparator();
    cont.addHeadline("Fälligkeitsliste für Zusatzbeträge");
    cont.addLabelPair("Fälligkeitsliste", control.getFaelligkeitsliste());
    cont.addInput(control.getFaelligkeitslistePuffer());
    cont.addLabelPair("Kompakte Abbuchung",
        control.getFaelligkeitslisteKompakteAbbuchung());
    cont.addLabelPair("Sollbuchungen zusammenfassen",
        control.getFaelligkeitslisteSollbuchungenZusammenfassen());
    cont.addSeparator();
    cont.addHeadline(
        "ACHTUNG! Nur ändern, wenn noch keine SEPA-Lastschriften durchgeführt wurden!");
    cont.addLabelPair("Quelle für SEPA-Mandatsreferenz (*)",
        control.getSepamandatidsourcemodel());
    cont.addText(
        "* Bei Auswahl der externen Mitgliedsnummer wird bei Nicht-Mitglieder die Individuelle ID verwendet!",
        false);

    ButtonArea buttons = new ButtonArea();
    buttons
        .addButton(new HelpButton(DokumentationUtil.EINSTELLUNGEN_ABRECHNUNG));
    buttons.addButton(new SaveButton(o -> control.handleStoreAbrechnung()));
    buttons.paint(this.getParent());
  }
}
