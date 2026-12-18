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
package de.jost_net.JVerein.gui.boxes;

import java.rmi.RemoteException;

import org.eclipse.swt.widgets.Composite;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.action.StartViewAction;
import de.jost_net.JVerein.gui.view.FaelligkeitslisteView;
import de.jost_net.JVerein.util.Faelligkeitsliste;
import de.willuhn.jameica.gui.boxes.AbstractBox;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.logging.Logger;

/**
 * Zeigt auf der Startseite, welche Zusatzbeträge demnächst abzurechnen sind.
 */
public class FaelligeEinzuege extends AbstractBox
{
  @Override
  public String getName()
  {
    return "JVerein Fällige Einzüge";
  }

  @Override
  public boolean getDefaultEnabled()
  {
    return true;
  }

  @Override
  public int getDefaultIndex()
  {
    return 1;
  }

  @Override
  public boolean isActive()
  {
    try
    {
      return (Boolean) Einstellungen.getEinstellung(Property.FAELLIGKEITSLISTE);
    }
    catch (Exception e)
    {
      Logger.error("Einstellung kann nicht gelesen werden", e);
      return false;
    }
  }

  @Override
  public void paint(Composite parent) throws RemoteException
  {
    LabelGroup group = new LabelGroup(parent, "Fällige Einzüge");
    String text;
    try
    {
      text = Faelligkeitsliste.laden().getZusammenfassung();
    }
    catch (Exception e)
    {
      Logger.error("Fälligkeitsliste kann nicht berechnet werden", e);
      text = "Die Fälligkeitsliste kann nicht berechnet werden: "
          + e.getMessage();
    }
    group.addText(text, true);
    ButtonArea buttons = new ButtonArea();
    buttons.addButton("Fälligkeitsliste",
        new StartViewAction(FaelligkeitslisteView.class), null, false,
        "office-calendar.png");
    group.addButtonArea(buttons);
  }
}
