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
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.jost_net.JVerein.rmi.Teilnehmer;
import de.jost_net.JVerein.rmi.Mitglied;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class TeilnehmerImpl extends AbstractJVereinDBObject
    implements Teilnehmer, IMitglied
{

  private static final long serialVersionUID = 380278347818535726L;

  public TeilnehmerImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "teilnehmer";
  }

  @Override
  public String getPrimaryAttribute()
  {
    return "id";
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
      if (getVeranstaltung() == null)
      {
        throw new ApplicationException("Bitte Veranstaltung auswählen!");
      }
      DBIterator<Teilnehmer> it = Einstellungen.getDBService()
          .createList(Teilnehmer.class);
      it.addFilter("veranstaltung = ?", this.getVeranstaltung().getID());
      it.addFilter("mitglied = ?", this.getMitglied().getID());
      it.setLimit(1);
      if (it.hasNext())
      {
        throw new ApplicationException(
            "Das Mitglied ist bereits bei der Veranstaltung eingetragen!");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Teilnehmer kann nicht gespeichert werden. Siehe system log.";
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
      if (getVeranstaltung() == null)
      {
        throw new ApplicationException("Bitte Veranstaltung auswählen!");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Teilnehmer kann nicht gespeichert werden. Siehe system log.";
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
    if ("veranstaltung".equals(arg0))
    {
      return Veranstaltung.class;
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
  public Veranstaltung getVeranstaltung() throws RemoteException
  {
    return (Veranstaltung) getAttribute("veranstaltung");
  }

  @Override
  public void setVeranstaltung(Long veranstaltung) throws RemoteException
  {
    setAttribute("veranstaltung", veranstaltung);
  }

  @Override
  public String getKommentar() throws RemoteException
  {
    return (String) getAttribute("kommentar");
  }

  @Override
  public void setKommentar(String kommentar) throws RemoteException
  {
    setAttribute("kommentar", kommentar);
  }

  @Override
  public Object getAttributeDefault(String fieldName)
  {
    switch (fieldName)
    {
      case "kommentar":
        return "";
      default:
        return null;
    }
  }

  @Override
  public String getObjektName()
  {
    return "Teilnehmer";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Teilnehmer";
  }

}
