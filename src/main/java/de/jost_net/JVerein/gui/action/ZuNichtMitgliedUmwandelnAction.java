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
package de.jost_net.JVerein.gui.action;

import java.rmi.RemoteException;

import org.eclipse.swt.SWT;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.view.NichtMitgliedDetailView;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.MitgliedNextBGruppe;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.SekundaereBeitragsgruppe;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.dialogs.SimpleDialog;
import de.willuhn.jameica.gui.util.SWTUtil;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class ZuNichtMitgliedUmwandelnAction implements Action
{
  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    Mitglied m = (Mitglied) context;
    try
    {
      SimpleDialog sd = new SimpleDialog(SimpleDialog.POSITION_CENTER);
      sd.setText("Bitte den Mitgliedstyp nacherfassen.");
      sd.setSideImage(SWTUtil.getImage("dialog-warning-large.png"));
      sd.setSize(400, SWT.DEFAULT);
      sd.setTitle("Daten nacherfassen");
      try
      {
        sd.open();
      }
      catch (Exception e)
      {
        Logger.error("Fehler", e);
      }
      m.setMitgliedstyp(Long.valueOf(Einstellungen.getSettingInt(
          "defaultmitgliedstyp", Integer.valueOf(Mitgliedstyp.SPENDER))));
      m.setEingabedatum();
      m.setBeitragsgruppe(null);
      m.setExterneMitgliedsnummer(null);
      m.setIndividuellerBeitrag(null);
      m.setEintritt("");
      m.setAustritt("");
      m.setKuendigung("");
      m.setSterbetag("");
      m.setVollZahlerID(null);
      JVereinDBService service = Einstellungen.getDBService();
      // Sekundäre Beitragsgruppen löschen
      DBIterator<SekundaereBeitragsgruppe> sit = service
          .createList(SekundaereBeitragsgruppe.class);
      sit.addFilter("mitglied = ? ", m.getID());
      while (sit.hasNext())
      {
        sit.next().delete();
      }
      // Zukünftige Beitragsgruppen löschen
      DBIterator<MitgliedNextBGruppe> mit = service
          .createList(MitgliedNextBGruppe.class);
      mit.addFilter(MitgliedNextBGruppe.COL_MITGLIED + " = ? ", m.getID());
      while (mit.hasNext())
      {
        mit.next().delete();
      }
      GUI.startView(NichtMitgliedDetailView.class.getName(), m);
    }
    catch (RemoteException e)
    {
      throw new ApplicationException(e);
    }
  }
}
