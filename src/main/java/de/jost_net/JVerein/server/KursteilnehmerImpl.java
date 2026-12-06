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
package de.jost_net.JVerein.server;

import java.rmi.RemoteException;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Kurs;
import de.jost_net.JVerein.rmi.Kursteilnehmer;
import de.jost_net.JVerein.rmi.Mitglied;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class KursteilnehmerImpl extends AbstractJVereinDBObject
    implements Kursteilnehmer, IMitglied
{

  private static final long serialVersionUID = 380278347818535726L;

  public KursteilnehmerImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "kursteilnehmer";
  }

  @Override
  public String getPrimaryAttribute()
  {
    return "id";
  }

  @Override
  protected void deleteCheck()
  {
    //
  }

  @Override
  protected void insertCheck() throws ApplicationException
  {
    try
    {
      if (getMitglied() == null)
      {
        throw new ApplicationException("Bitte Mitglied eingeben!");
      }
      if (getKurs() == null)
      {
        throw new ApplicationException("Bitte Kurs auswählen!");
      }
      DBIterator<Kursteilnehmer> it = Einstellungen.getDBService()
          .createList(Kursteilnehmer.class);
      it.addFilter("kurs = ?", this.getKurs().getID());
      it.addFilter("mitglied = ?", this.getMitglied().getID());
      it.setLimit(1);
      if (it.hasNext())
      {
        throw new ApplicationException(
            "Das Mitglied ist bereits bei dem Kurs eingetragen!");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Kurssteilnehmer kann nicht gespeichert werden. Siehe system log.";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    try
    {
      if (getMitglied() == null)
      {
        throw new ApplicationException("Bitte Mitglied eingeben!");
      }
      if (getKurs() == null)
      {
        throw new ApplicationException("Bitte Kurs auswählen!");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Kursteilnehmer kann nicht gespeichert werden. Siehe system log.";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {
    if ("mitglied".equals(arg0))
    {
      return Mitglied.class;
    }
    if ("kurs".equals(arg0))
    {
      return Kurs.class;
    }
    return null;
  }

  @Override
  public Mitglied getMitglied() throws RemoteException
  {
    return (Mitglied) getAttribute("mitglied");
  }

  @Override
  public void setMitglied(Integer mitglied) throws RemoteException
  {
    setAttribute("mitglied", mitglied);
  }

  @Override
  public Kurs getKurs() throws RemoteException
  {
    return (Kurs) getAttribute("kurs");
  }

  @Override
  public void setKurs(Long kurs) throws RemoteException
  {
    setAttribute("kurs", kurs);
  }

  @Override
  public String getErgebnis() throws RemoteException
  {
    return (String) getAttribute("ergebnis");
  }

  @Override
  public void setErgebnis(String ergebnis) throws RemoteException
  {
    setAttribute("ergebnis", ergebnis);
  }

  @Override
  public Object getAttributeDefault(String fieldName)
  {
    switch (fieldName)
    {
      case "ergebnis":
        return "";
      default:
        return null;
    }
  }

  @Override
  public String getObjektName()
  {
    return "Kursteilnehmer";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Kursteilnehmer";
  }

}
