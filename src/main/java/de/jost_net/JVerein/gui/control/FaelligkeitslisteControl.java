/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not,
 * see <http://www.gnu.org/licenses/>.
 *
 **********************************************************************/
package de.jost_net.JVerein.gui.control;

import java.rmi.RemoteException;

import org.eclipse.swt.widgets.TableItem;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.formatter.ZahlungswegFormatter;
import de.jost_net.JVerein.gui.menu.FaelligkeitslisteMenu;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.ZusatzbetragDetailView;
import de.jost_net.JVerein.util.FaelligerPosten;
import de.jost_net.JVerein.util.Faelligkeitsliste;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.willuhn.jameica.gui.AbstractControl;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.formatter.CurrencyFormatter;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.jameica.gui.parts.Column;
import de.willuhn.jameica.gui.util.Color;

public class FaelligkeitslisteControl extends AbstractControl
{
  private Faelligkeitsliste liste;

  private JVereinTablePart tablePart;

  public FaelligkeitslisteControl(AbstractView view)
  {
    super(view);
  }

  private Faelligkeitsliste getListe() throws RemoteException
  {
    if (liste == null)
    {
      liste = Faelligkeitsliste.laden();
    }
    return liste;
  }

  public String getZusammenfassung() throws RemoteException
  {
    return getListe().getZusammenfassung();
  }

  public JVereinTablePart getTablePart() throws RemoteException
  {
    if (tablePart != null)
    {
      return tablePart;
    }
    tablePart = new JVereinTablePart(getListe().getPosten(),
        context -> GUI.startView(ZusatzbetragDetailView.class,
            ((FaelligerPosten) context).getZusatzbetrag()));
    tablePart.addColumn("Einzugstag", "einzugstag",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    tablePart.addColumn("Fälligkeit", "faelligkeit",
        new DateFormatter(new JVDateFormatTTMMJJJJ()));
    tablePart.addColumn("Mitglied", "mitglied");
    tablePart.addColumn("Zahler", "zahler");
    tablePart.addColumn("Buchungstext", "buchungstext");
    tablePart.addColumn("Betrag", "betrag",
        new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT), false,
        Column.ALIGN_RIGHT);
    tablePart.addColumn("Zahlungsweg", "zahlungsweg",
        new ZahlungswegFormatter());
    tablePart.addColumn("Hinweis", "hinweis");
    // Posten mit Hinweis ausgrauen
    tablePart.setFormatter((TableItem item) -> {
      if (item != null && item.getData() instanceof FaelligerPosten
          && ((FaelligerPosten) item.getData()).hasHinweis())
      {
        item.setForeground(Color.COMMENT.getSWTColor());
      }
    });
    tablePart.setContextMenu(new FaelligkeitslisteMenu());
    return tablePart;
  }
}
