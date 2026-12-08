/**********************************************************************
 * 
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
 **********************************************************************/
package de.jost_net.JVerein.gui.menu;

import java.rmi.RemoteException;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.action.ForderungAction;
import de.jost_net.JVerein.gui.action.VeranstaltungDetailAction;
import de.jost_net.JVerein.gui.action.MitgliedDetailAction;
import de.jost_net.JVerein.gui.action.MitgliedMailSendenAction;
import de.jost_net.JVerein.gui.action.StartViewAction;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.FreiesFormularMailView;
import de.jost_net.JVerein.gui.view.TeilnehmerDetailView;
import de.jost_net.JVerein.keys.FormularArt;
import de.jost_net.JVerein.rmi.Formular;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.parts.CheckedContextMenuItem;
import de.willuhn.jameica.gui.parts.CheckedSingleContextMenuItem;
import de.willuhn.jameica.gui.parts.ContextMenu;
import de.willuhn.jameica.gui.parts.ContextMenuItem;

/**
 * Kontext-Menu zu den Teilnehmern
 */
public class TeilnehmerMenu extends ContextMenu
{

  /**
   * Erzeugt ein Kontext-Menu fuer die Liste der Teilnehmer.
   * 
   * @throws RemoteException
   */
  public TeilnehmerMenu(JVereinTablePart part) throws RemoteException
  {
    addItem(new CheckedSingleContextMenuItem("Bearbeiten",
        new EditAction(TeilnehmerDetailView.class), "text-x-generic.png"));
    addItem(new DeleteMenueItem());
    addItem(ContextMenuItem.SEPARATOR);
    if (part != null)
    {
      addItem(new CheckedSingleContextMenuItem("Mitglied anzeigen",
          new MitgliedDetailAction(), "user-friends.png"));
    }
    else
    {
      addItem(new CheckedSingleContextMenuItem("Veranstaltung anzeigen",
          new VeranstaltungDetailAction(), "chalkboard-teacher.png"));
    }
    addItem(new CheckedContextMenuItem("Forderung erstellen",
        new ForderungAction(), "lastschrift.png"));
    if (part != null)
    {
      addItem(new CheckedContextMenuItem("Mail senden",
          new MitgliedMailSendenAction(), "envelope-open.png"));

      DBIterator<Formular> it = Einstellungen.getDBService()
          .createList(Formular.class);
      it.addFilter("art = ?", FormularArt.FREIESFORMULAR.getKey());
      if (it.hasNext())
      {
        addItem(new CheckedContextMenuItem("Freie Formulare",
            new StartViewAction(FreiesFormularMailView.class, true),
            "document-print.png"));
      }
    }
  }
}
