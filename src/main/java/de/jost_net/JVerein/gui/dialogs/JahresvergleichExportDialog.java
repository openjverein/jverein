/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 *  even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not,
 * see <http://www.gnu.org/licenses/>.
 **********************************************************************/
package de.jost_net.JVerein.gui.dialogs;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.EnumSet;

import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog.ExportArt;
import de.jost_net.JVerein.io.JahresvergleichDaten.Abschnitt;
import de.jost_net.JVerein.io.JahresvergleichPDF;
import de.willuhn.jameica.gui.input.CheckboxInput;
import de.willuhn.jameica.gui.util.TabGroup;
import de.willuhn.util.ApplicationException;

/** Exportdialog für die auswählbaren Abschnitte des Jahresvergleichs. */
public class JahresvergleichExportDialog extends SaldoPartExportDialog
{
  private final JahresvergleichPDF export;

  private final boolean projekteAktiviert;

  private CheckboxInput gesamtUebersicht;

  private CheckboxInput buchungsartenvergleich;

  private CheckboxInput projektvergleich;

  public JahresvergleichExportDialog(JahresvergleichPDF export,
      boolean projekteAktiviert, String title, String subtitle, String filename)
      throws ApplicationException, RemoteException
  {
    super(export, new ArrayList<>(), "Jahresvergleich.Export.", ExportArt.PDF,
        title, subtitle, filename);
    this.export = export;
    this.projekteAktiviert = projekteAktiviert;
  }

  @Override
  protected boolean hasAdditionalOptions()
  {
    return true;
  }

  @Override
  protected void addAdditionalOptions(TabGroup tabOptionen)
      throws RemoteException
  {
    gesamtUebersicht = new CheckboxInput(true);
    gesamtUebersicht.setName("Gesamtübersicht ausgeben");
    tabOptionen.addInput(gesamtUebersicht);

    buchungsartenvergleich = new CheckboxInput(true);
    buchungsartenvergleich.setName("Buchungsartenvergleich ausgeben");
    tabOptionen.addInput(buchungsartenvergleich);

    if (projekteAktiviert)
    {
      projektvergleich = new CheckboxInput(true);
      projektvergleich.setName("Projektvergleich ausgeben");
      tabOptionen.addInput(projektvergleich);
    }
  }

  @Override
  protected void resetAdditionalOptions()
  {
    if (gesamtUebersicht != null)
    {
      gesamtUebersicht.setValue(true);
    }
    if (buchungsartenvergleich != null)
    {
      buchungsartenvergleich.setValue(true);
    }
    if (projektvergleich != null)
    {
      projektvergleich.setValue(true);
    }
  }

  @Override
  protected void export() throws ApplicationException
  {
    EnumSet<Abschnitt> abschnitte = EnumSet.noneOf(Abschnitt.class);
    if (Boolean.TRUE.equals(gesamtUebersicht.getValue()))
    {
      abschnitte.add(Abschnitt.GESAMT);
    }
    if (Boolean.TRUE.equals(buchungsartenvergleich.getValue()))
    {
      abschnitte.add(Abschnitt.BUCHUNGSART);
    }
    if (projektvergleich != null
        && Boolean.TRUE.equals(projektvergleich.getValue()))
    {
      abschnitte.add(Abschnitt.PROJEKT);
    }
    if (abschnitte.isEmpty())
    {
      throw new ApplicationException(
          "Bitte wählen Sie mindestens einen Bereich für den Bericht aus.");
    }
    export.setAbschnitte(abschnitte);
    super.export();
  }
}
