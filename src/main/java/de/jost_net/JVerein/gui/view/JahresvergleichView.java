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

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.TabFolder;

import de.jost_net.JVerein.gui.control.JahresvergleichControl;
import de.jost_net.JVerein.io.JahresvergleichDaten.Abschnitt;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.ColumnLayout;
import de.willuhn.jameica.gui.util.TabGroup;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.SimpleContainer;

/** Oberfläche zum Erstellen des Jahresvergleichs. */
public class JahresvergleichView extends AbstractView
{
  @Override
  public void bind() throws Exception
  {
    GUI.getView().setTitle("Jahresvergleich");
    JahresvergleichControl control = new JahresvergleichControl(this);

    LabelGroup zeitraum = new LabelGroup(getParent(), "Bericht konfigurieren");
    ColumnLayout zeitraumSpalten = new ColumnLayout(
        zeitraum.getComposite(), 2);
    SimpleContainer jahre = new SimpleContainer(zeitraumSpalten.getComposite());
    jahre.addLabelPair("Geschäftsjahr", control.getAktuellesJahrInput());
    jahre.addLabelPair("Vergleichsjahr", control.getVorjahrInput());
    SimpleContainer zeitraeume = new SimpleContainer(
        zeitraumSpalten.getComposite());
    zeitraeume.addLabelPair("Zeitraum", control.getZeitraumAktuellInput());
    zeitraeume.addLabelPair("Vergleichszeitraum",
        control.getZeitraumVorjahrInput());

    TabFolder folder = new TabFolder(getParent(), SWT.NONE);
    folder.setLayoutData(new GridData(GridData.FILL_BOTH));

    TabGroup gesamt = new TabGroup(folder, "1. Gesamtübersicht", true, 1);
    control.getGesamtUebersichtInput().setName("Im PDF berücksichtigen");
    control.getGesamtUebersichtInput().paint(gesamt.getComposite());
    control.getGesamtTablePart().paint(gesamt.getComposite());

    TabGroup buchungsarten = new TabGroup(folder,
        "2. Buchungsartenvergleich", true, 1);
    control.getBuchungsartenvergleichInput()
        .setName("Im PDF berücksichtigen");
    control.getBuchungsartenvergleichInput().paint(
        buchungsarten.getComposite());
    control.getBuchungsartenTablePart().paint(buchungsarten.getComposite());

    if (control.getProjektvergleichInput() != null)
    {
      TabGroup projekte = new TabGroup(folder, "3. Projektvergleich", true, 1);
      control.getProjektvergleichInput().setName("Im PDF berücksichtigen");
      control.getProjektvergleichInput().paint(projekte.getComposite());
      control.getProjektTablePart().paint(projekte.getComposite());
    }

    control.aktualisiereVergleichTableParts();
    control.setAktiverAbschnitt(Abschnitt.GESAMT);
    folder.addSelectionListener(new SelectionListener()
    {
      @Override
      public void widgetSelected(SelectionEvent event)
      {
        switch (folder.getSelectionIndex())
        {
          case 1:
            control.setAktiverAbschnitt(Abschnitt.BUCHUNGSART);
            break;
          case 2:
            control.setAktiverAbschnitt(Abschnitt.PROJEKT);
            break;
          default:
            control.setAktiverAbschnitt(Abschnitt.GESAMT);
        }
      }

      @Override
      public void widgetDefaultSelected(SelectionEvent event)
      {
        // Keine zusätzliche Aktion beim Standardereignis.
      }
    });

    ButtonArea buttons = new ButtonArea();
    buttons.addButton(new HelpButton(DokumentationUtil.JAHRESVERGLEICH));
    buttons.paint(getParent());

    GUI.getView().addPanelButton(control.getCSVPanelButton());
    GUI.getView().addPanelButton(control.getPDFPanelButton());
    GUI.getView().addPanelButton(control.getSpaltenPanelButton());
  }
}
