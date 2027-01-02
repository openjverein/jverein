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
package de.jost_net.JVerein.gui.dialogs;

import java.math.BigDecimal;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.DBTools.DBTransaction;
import de.jost_net.JVerein.gui.control.SollbuchungDetailControl;
import de.jost_net.JVerein.gui.control.SollbuchungPositionControl;
import de.jost_net.JVerein.gui.input.MitgliedSearchInput;
import de.jost_net.JVerein.gui.parts.ButtonAreaRtoL;
import de.jost_net.JVerein.gui.parts.ButtonRtoL;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.gui.parts.SaveButton;
import de.jost_net.JVerein.gui.view.DokumentationUtil;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.dialogs.AbstractDialog;
import de.willuhn.jameica.gui.input.DateInput;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextAreaInput;
import de.willuhn.jameica.gui.util.ColumnLayout;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.SimpleContainer;
import de.willuhn.logging.Logger;

/**
 * Dialog zur Bearbeitung einer Splitbuchung.
 */
public class SollbuchungNeuDialog extends AbstractDialog<Boolean>
{

  private SollbuchungDetailControl sollbControl;

  private SollbuchungPositionControl sollbPosControl;

  private Sollbuchung sollbuchung;

  private SollbuchungPosition sollbuchungPosition;

  private Boolean edit = false;

  public SollbuchungNeuDialog(Sollbuchung sollbuchung)
  {
    super(AbstractDialog.POSITION_CENTER);
    setTitle("Neue Sollbuchung");
    this.sollbuchung = sollbuchung;
  }

  @Override
  protected void paint(Composite parent) throws Exception
  {
    sollbuchungPosition = (SollbuchungPosition) Einstellungen.getDBService()
        .createObject(SollbuchungPosition.class, null);

    sollbControl = new SollbuchungDetailControl(null, sollbuchung);
    sollbControl.isSollbuchungEditable();
    sollbPosControl = new SollbuchungPositionControl(null, sollbuchungPosition);

    LabelGroup group = new LabelGroup(parent, null);
    ColumnLayout cols = new ColumnLayout(group.getComposite(), 2);
    // Sollbuchung
    SimpleContainer left = new SimpleContainer(cols.getComposite());
    left.addHeadline("Sollbuchung");
    left.addLabelPair("Mitglied", sollbControl.getMitglied());
    DateInput datumInput = sollbControl.getDatum();
    datumInput.addListener(event -> {
      if (event.type != SWT.Selection && event.type != SWT.FocusOut)
      {
        return;
      }
      try
      {
        if (sollbPosControl.getDatum().getValue() == null)
        {
          sollbPosControl.getDatum()
              .setValue(sollbControl.getDatum().getValue());
        }
      }
      catch (Exception e)
      {
        //
      }
    });
    left.addLabelPair("Datum", datumInput);
    TextAreaInput zweckInput = sollbControl.getZweck1();
    zweckInput.addListener(event -> {
      if (event.type != SWT.Selection && event.type != SWT.FocusOut)
      {
        return;
      }
      try
      {
        String zweck = (String) sollbPosControl.getZweck().getValue();
        if (zweck == null || zweck.isEmpty())
        {
          sollbPosControl.getZweck()
              .setValue(sollbControl.getZweck1().getValue());
        }
      }
      catch (Exception e)
      {
        //
      }
    });
    left.addLabelPair("Verwendungszweck", zweckInput);
    left.addLabelPair("Zahlungsweg", sollbControl.getZahlungsweg());
    left.addLabelPair("Mitglied zahlt selbst",
        sollbControl.getMitgliedzahltSelbst());

    // Sollbuchungsposition, Datum und Zweck wird von Sollbuchung genommen
    SimpleContainer right = new SimpleContainer(cols.getComposite());
    right.addHeadline("Sollbuchungsposition");
    right.addLabelPair("Betrag", sollbPosControl.getBetrag());
    DateInput date = sollbPosControl.getDatum();
    date.setMandatory(false);
    right.addLabelPair("Datum", date);
    Input zweck = sollbPosControl.getZweck();
    zweck.setMandatory(false);
    right.addLabelPair("Zweck", zweck);
    right.addLabelPair("Buchungsart", sollbPosControl.getBuchungsart());
    if ((Boolean) Einstellungen
        .getEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG))
    {
      right.addLabelPair("Buchungsklasse", sollbPosControl.getBuchungsklasse());
    }
    if ((Boolean) Einstellungen.getEinstellung(Property.STEUERINBUCHUNG))
    {
      right.addLabelPair("Steuer", sollbPosControl.getSteuer());
    }

    ButtonAreaRtoL buttons = new ButtonAreaRtoL();
    buttons
        .addButton(new HelpButton(DokumentationUtil.MITGLIEDSKONTO_UEBERSICHT));

    // Speichern und zurück zum View
    buttons.addButton(new SaveButton(context -> {
      if (!handleStore())
      {
        return;
      }
      edit = false;
      close();
    }));

    // Speichern und Sollbuchung anzeigen
    buttons.addButton("Speichern und Anzeigen", context -> {
      if (!handleStore())
      {
        return;
      }
      edit = true;
      close();
    }, null, false, "document-save.png");

    // Speichern und neue Sollbuchung erzeugen
    // Es wird nur angeboten wenn es nicht im Mitgliedskonto Tab eines Mitglieds
    // aufgerufen wurde
    if (sollbControl.getMitglied().getValue() == null)
    {
      buttons.addButton(new ButtonRtoL("Speichern und Neu", context -> {
        if (!handleStore())
        {
          return;
        }
        try
        {
          sollbuchung = (Sollbuchung) Einstellungen.getDBService()
              .createObject(Sollbuchung.class, null);
          sollbControl.setSollbuchung(sollbuchung);
          sollbuchungPosition = (SollbuchungPosition) Einstellungen
              .getDBService().createObject(SollbuchungPosition.class, null);
          sollbPosControl.setSollbuchungPosition(sollbuchungPosition);
          Input mitgliedInput = sollbControl.getMitglied();
          if (mitgliedInput instanceof SelectInput)
          {
            ((SelectInput) mitgliedInput).setPreselected(null);
          }
          else if (mitgliedInput instanceof MitgliedSearchInput)
          {
            ((MitgliedSearchInput) mitgliedInput).setValue("Zum Suchen tippen");
          }
        }
        catch (Exception e)
        {
          String fehler = "Fehler beim erzeugen der Sollbuchung";
          GUI.getStatusBar().setErrorText(fehler);
        }
      }, null, false, "go-next.png", "CTRL+SHIFT+S"));
    }

    // Aktion abbrechen
    buttons.addButton("Abbrechen", context -> {
      edit = false;
      close();
    }, null, false, "process-stop.png");
    buttons.paint(parent);

    getShell().setMinimumSize(getShell().computeSize(SWT.DEFAULT, SWT.DEFAULT));

  }

  /**
   * @see de.willuhn.jameica.gui.dialogs.AbstractDialog#getData()
   */
  @Override
  public Boolean getData() throws Exception
  {
    return edit;
  }

  private boolean handleStore()
  {
    try
    {
      DBTransaction.run(() -> {
        // Betrag hier direkt setzen weil er nicht in prepareStore() gesetzt
        // wird
        // Er ist ja nicht editierbar sondern wird aus den Positionen berechnet
        sollbuchung
            .setBetrag((BigDecimal) sollbPosControl.getBetrag().getValue());
        if (sollbPosControl.getDatum().getValue() == null)
        {
          sollbPosControl.getDatum()
              .setValue(sollbControl.getDatum().getValue());
        }
        String zweck = (String) sollbPosControl.getZweck().getValue();
        if (zweck == null || zweck.isEmpty())
        {
          sollbPosControl.getZweck()
              .setValue(sollbControl.getZweck1().getValue());
        }
        Mitglied m = (Mitglied) sollbControl.getMitglied().getValue();
        if (!(Boolean) sollbControl.getMitgliedzahltSelbst().getValue()
            && m != null && m.getAbweichenderZahler() != null)
        {
          sollbControl.getZahler().setValue(m.getAbweichenderZahler());
        }
        else
        {
          sollbControl.getZahler().setValue(m);
        }
        sollbControl.handleStore();
        sollbuchungPosition.setSollbuchung(sollbuchung.getID());
        sollbPosControl.handleStore();
      });
      return true;
    }
    catch (Exception e)
    {
      String fehler = "Fehler beim speichern der Sollbuchung";
      Logger.error(fehler, e);
      GUI.getStatusBar().setErrorText(fehler + ": " + e.getMessage());
      return false;
    }
  }

}
