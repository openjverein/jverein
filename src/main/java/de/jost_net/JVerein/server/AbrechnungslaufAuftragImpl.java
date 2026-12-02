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
package de.jost_net.JVerein.server;

import java.rmi.RemoteException;

import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.AbrechnungslaufAuftrag;

public class AbrechnungslaufAuftragImpl extends AbstractJVereinDBObject
    implements AbrechnungslaufAuftrag
{
  private static final long serialVersionUID = 1L;

  public AbrechnungslaufAuftragImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "abrechnungslaufauftrag";
  }

  @Override
  public String getPrimaryAttribute()
  {
    return "id";
  }

  @Override
  protected Class<?> getForeignObject(String field)
  {
    if ("abrechnungslauf".equals(field))
    {
      return Abrechnungslauf.class;
    }
    return null;
  }

  @Override
  public Abrechnungslauf getAbrechnungslauf() throws RemoteException
  {
    return (Abrechnungslauf) getAttribute("abrechnungslauf");
  }

  @Override
  public void setAbrechnungslauf(Abrechnungslauf abrechnungslauf)
      throws RemoteException
  {
    setAttribute("abrechnungslauf", Integer.valueOf(abrechnungslauf.getID()));
  }

  @Override
  public String getHibiscusId() throws RemoteException
  {
    Object id = getAttribute("hibiscusid");
    return id == null ? null : id.toString();
  }

  @Override
  public void setHibiscusId(String hibiscusId) throws RemoteException
  {
    setAttribute("hibiscusid", Long.valueOf(hibiscusId));
  }

  @Override
  public String getObjektName()
  {
    return "Hibiscus-Auftrag eines Abrechnungslaufs";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Hibiscus-Aufträge von Abrechnungsläufen";
  }
}
