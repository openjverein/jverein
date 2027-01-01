/**********************************************************************
 * basiert auf dem KontoAuswahlDialog aus Hibiscus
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

import java.util.ArrayList;

import org.eclipse.swt.events.DisposeEvent;
import org.eclipse.swt.events.DisposeListener;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.formatter.BuchungsartFormatter;
import de.jost_net.JVerein.gui.formatter.IBANFormatter;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.util.JVDateFormatDATETIME;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.dialogs.AbstractDialog;
import de.willuhn.jameica.gui.formatter.CurrencyFormatter;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.jameica.gui.formatter.Formatter;
import de.willuhn.jameica.gui.input.LabelInput;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.system.Settings;

/**
 * Ein Dialog, ueber den man ein Konto auswaehlen kann.
 */
public class BuchungUebernahmeProtokollDialog extends AbstractDialog<Buchung>
{
  private static final String WINDOW_WIDTH = "window.width";

  private static final String WINDOW_HEIGHT = "window.height";

  private static final int DEFAULT_WINDOW_WIDTH = 650;

  private static final int DEFAULT_WINDOW_HEIGHT = 400;

  private final Settings settings = new Settings(BuchungUebernahmeProtokollDialog.class);

  private ArrayList<Buchung> buchungen;

  private Buchung fehlerbuchung;

  private Exception exception;

  public BuchungUebernahmeProtokollDialog(ArrayList<Buchung> buchungen,
      Buchung fehlerbuchung, Exception exeption)
  {
    super(AbstractDialog.POSITION_CENTER);
    super.setSize(getSettingPositiveNumber(settings, WINDOW_WIDTH, DEFAULT_WINDOW_WIDTH),
        getSettingPositiveNumber(settings, WINDOW_HEIGHT, DEFAULT_WINDOW_HEIGHT));
    this.setTitle("Buchungsübernahme Hibiscus->JVerein");
    this.buchungen = buchungen;
    this.fehlerbuchung = fehlerbuchung;
    this.exception = exeption;
  }

  @Override
  protected void paint(Composite parent) throws Exception
  {
    getShell().addDisposeListener(new DisposeListener()
    {
      @Override
      public void widgetDisposed(DisposeEvent event)
      {
        Point size = ((Shell) event.widget).getSize();
        if (size.x > 0 && size.y > 0)
        {
          settings.setAttribute(WINDOW_WIDTH, size.x);
          settings.setAttribute(WINDOW_HEIGHT, size.y);
        }
      }
    });

    // LabelGroup group = new LabelGroup(parent, "Übernommene Buchungen");

    final JVereinTablePart bu = new JVereinTablePart(buchungen, null);
    bu.addColumn("Nr", "id-int");
    bu.addColumn("Konto", "konto");
    bu.addColumn("Datum", "datum",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    bu.addColumn("Name", "name");
    bu.addColumn("IBAN oder Kontonummer", "iban", new IBANFormatter());
    bu.addColumn("Verwendungszweck", "zweck", new Formatter()
    {

      @Override
      public String format(Object value)
      {
        if (value == null)
        {
          return null;
        }
        String s = value.toString();
        s = s.replaceAll("\r\n", " ");
        s = s.replaceAll("\r", " ");
        s = s.replaceAll("\n", " ");
        return s;
      }
    });
    bu.addColumn("Betrag", "betrag",
        new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT));
    bu.addColumn("Buchungsart", "buchungsart", new BuchungsartFormatter());
    bu.paint(parent);

    if (exception != null)
    {
      LabelGroup lbFehler = new LabelGroup(parent, "Fehler");
      if (fehlerbuchung != null)
      {
        lbFehler.addInput(new LabelInput(
            new JVDateFormatDATETIME().format(fehlerbuchung.getDatum())));
        lbFehler.addInput(new LabelInput(fehlerbuchung.getName()));
        lbFehler.addInput(new LabelInput(fehlerbuchung.getZweck()));
        lbFehler.addInput(new LabelInput(
            Einstellungen.BIGDECIMALFORMAT.format(fehlerbuchung.getBetrag())));
        lbFehler.addText(exception.getMessage(), true);
      }
    }

    ButtonArea b = new ButtonArea();
    b.addButton("OK", new Action()
    {
      @Override
      public void handleAction(Object context)
      {
        close();
      }
    }, null, true, "ok.png");
    b.paint(parent);
  }

  static int getSettingPositiveNumber(Settings settings, String key, int defaultNumber)
  {
    try
    {
      int size = settings.getInt(key, defaultNumber);
      return size > 0 ? size : defaultNumber;
    }
    catch (NumberFormatException e)
    {
      return defaultNumber;
    }
  }

  @Override
  protected Buchung getData() throws Exception
  {
    return null;
  }

}
