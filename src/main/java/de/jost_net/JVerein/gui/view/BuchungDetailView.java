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

import java.rmi.RemoteException;

import de.jost_net.JVerein.gui.action.BuchungNeuAction;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.action.SplitbuchungNeuAction;
import de.jost_net.JVerein.gui.control.Savable;
import de.jost_net.JVerein.gui.control.BuchungDetailControl;
import de.jost_net.JVerein.keys.Kontenfilter;
import de.jost_net.JVerein.gui.parts.ButtonAreaRtoL;
import de.jost_net.JVerein.gui.parts.ButtonRtoL;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.gui.parts.SaveButton;
import de.jost_net.JVerein.keys.Kontoart;
import de.jost_net.JVerein.keys.SplitbuchungTyp;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.server.SplitBuchung;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class BuchungDetailView extends AbstractDetailView
{
  private BuchungDetailControl control;

  @Override
  public void bind() throws Exception
  {
    Kontenfilter art = Kontenfilter.GELDKONTO;
    if (this.getCurrentObject() != null
        && this.getCurrentObject() instanceof Buchung)
    {
      Buchung bu = (Buchung) this.getCurrentObject();
      if (bu.getKonto() != null
          && bu.getKonto().getKontoArt() == Kontoart.ANLAGE)
        art = Kontenfilter.ANLAGEKONTO;
    }
    control = new BuchungDetailControl(this, art);

    final boolean editable = control.isBuchungEditable();
    final SplitBuchung splitbuchung = control.getBuchung().getSplitbuchung();

    control.getBuchungPart().paint(this.getParent());

    ButtonAreaRtoL buttons = new ButtonAreaRtoL();
    buttons.addButton(new HelpButton(DokumentationUtil.BUCHUNGEN));
    buttons.addButton(control.getZurueckButton());
    buttons.addButton(control.getInfoButton());
    buttons.addButton(control.getVorButton());

    if (splitbuchung == null && control.getBuchung().getSplitId() != null)
    {
      buttons.addButton("Splitbuchung anzeigen",
          new EditAction(SplitbuchungDetailView.class),
          new SplitBuchung(control.getBuchung()), false, "edit-copy.png");
    }

    buttons.addButton(control.getBuchungsbelegButton());

    ButtonRtoL saveButton = new SaveButton(o -> {
      try
      {
        control.handleStore();

        // Bei Splitbuchungen nach dem Speichern zurück zu Splitübersicht
        if (splitbuchung != null)
        {
          GUI.startPreviousView();
        }
      }
      catch (Exception e)
      {
        GUI.getStatusBar().setErrorText(e.getMessage());
      }
    });
    saveButton.setEnabled(editable);
    buttons.addButton(saveButton);

    ButtonRtoL saveNextButton = new ButtonRtoL("Speichern und neu", context -> {
      try
      {
        control.handleStore();

        // Bei Splitbuchungen neue Splitbuchung
        if (splitbuchung != null)
        {
          if (splitbuchung.getSumme(SplitbuchungTyp.HAUPT)
              .compareTo(splitbuchung.getSumme(SplitbuchungTyp.SPLIT)) != 0)
          {
            new SplitbuchungNeuAction().handleAction(splitbuchung);
          }
          else
          {
            GUI.startPreviousView();
          }
        }
        else
        {
          new BuchungNeuAction(null, control).handleAction(null);
        }
        GUI.getStatusBar().setSuccessText("Buchung übernommen");
      }
      catch (Exception e)
      {
        GUI.getStatusBar().setErrorText(e.getMessage());
      }
    }, null, false, "go-next.png", "CTRL+SHIFT+S");
    saveNextButton.setEnabled(editable);
    if (control.getBuchung().isNewObject())
    {
      buttons.addButton(saveNextButton);
    }

    buttons.paint(getParent());

    GUI.getView().addPanelButton(control.getSpaltenPanelButton());
  }

  @Override
  protected Savable getControl()
  {
    return control;
  }

  @Override
  public void unbind() throws OperationCanceledException, ApplicationException
  {
    // Bei Splitbuchunge Funktioniert die Änderungsüberwachung nicht, da nicht
    // direkt gespeichert wird.
    try
    {
      if (control.getBuchung().getSplitbuchung() == null)
      {
        super.unbind();
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Fehler bei Unbind", e);
      throw new ApplicationException("Fehler, siehe Systemlog");
    }
  }
}
