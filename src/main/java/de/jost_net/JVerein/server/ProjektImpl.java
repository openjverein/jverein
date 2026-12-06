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
package de.jost_net.JVerein.server;

import java.rmi.RemoteException;
import java.util.Date;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Projekt;
import de.jost_net.JVerein.rmi.Wirtschaftsplan;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class ProjektImpl extends AbstractJVereinDBObject implements Projekt
{

  private static final long serialVersionUID = 1L;

  private static final String STARTDATUM = "startdatum";

  private static final String ENDEDATUM = "endedatum";

  public ProjektImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "projekt";
  }

  @Override
  public String getPrimaryAttribute()
  {
    return "bezeichnung";
  }

  @Override
  protected void deleteCheck() throws ApplicationException
  {
    try
    {
      DBIterator<Buchung> it = Einstellungen.getDBService()
          .createList(Buchung.class);
      it.addFilter("projekt = ?", getID());
      it.setLimit(1);
      if (it.hasNext())
      {
        throw new ApplicationException(
            "Es existieren Buchungen mit diesem Projekt.");
      }

      it = Einstellungen.getDBService().createList(Wirtschaftsplan.class);
      it.addFilter("projekt = ?", getID());
      it.setLimit(1);
      if (it.hasNext())
      {
        throw new ApplicationException(
            "Es existieren Wirtschaftspläne mit diesem Projekt.");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Projekt kann nicht gespeichert werden. Siehe system log";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected void insertCheck() throws ApplicationException
  {
    try
    {
      if (getBezeichnung() == null || getBezeichnung().isEmpty())
      {
        throw new ApplicationException("Bitte Bezeichnung eingeben!");
      }

      if (isStartDatumGesetzt() && isEndeDatumGesetzt()
          && getEndeDatum().before(getStartDatum()))
      {
        throw new ApplicationException(
            "Endedatum muss nach dem Startdatum liegen!");
      }
    }
    catch (RemoteException e)
    {
      Logger.error("insert check of projekt failed", e);
      throw new ApplicationException(
          "Projekt kann nicht gespeichert werden. Siehe system log.");
    }
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    insertCheck();
  }

  @Override
  protected Class<?> getForeignObject(String field)
  {
    return null;
  }

  @Override
  public String getBezeichnung() throws RemoteException
  {
    return (String) getAttribute("bezeichnung");
  }

  @Override
  public void setBezeichnung(String bezeichnung) throws RemoteException
  {
    setAttribute("bezeichnung", bezeichnung);
  }

  @Override
  public Date getStartDatum() throws RemoteException
  {
    Date d = (Date) getAttribute(STARTDATUM);
    if (d == null)
    {
      return Einstellungen.NODATE;
    }

    return d;
  }

  @Override
  public void setStartDatum(Date startDatum) throws RemoteException
  {
    setAttribute(STARTDATUM, startDatum);
  }

  @Override
  public void setStartDatum(String startDatum) throws RemoteException
  {
    setAttribute(STARTDATUM, toDate(startDatum));
  }

  @Override
  public Date getEndeDatum() throws RemoteException
  {
    Date d = (Date) getAttribute(ENDEDATUM);
    if (d == null)
    {
      return Einstellungen.NODATE;
    }
    return d;
  }

  @Override
  public void setEndeDatum(Date endeDatum) throws RemoteException
  {
    setAttribute(ENDEDATUM, endeDatum);
  }

  @Override
  public void setEndeDatum(String endeDatum) throws RemoteException
  {
    setAttribute(ENDEDATUM, toDate(endeDatum));
  }

  @Override
  public boolean isStartDatumGesetzt() throws RemoteException
  {
    return getAttribute(STARTDATUM) != null;
  }

  @Override
  public boolean isEndeDatumGesetzt() throws RemoteException
  {
    return getAttribute(ENDEDATUM) != null;
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    return super.getAttribute(fieldName);
  }

  private Date toDate(String datum)
  {
    Date d = null;

    try
    {
      d = new JVDateFormatTTMMJJJJ().parse(datum);
    }
    catch (Exception e)
    {
      //
    }
    return d;
  }

  @Override
  public String getObjektName()
  {
    return "Projekt";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Projekte";
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.BEZEICHNUNG, Filter.DATUM_ENDE_VON,
        Filter.DATUM_ENDE_BIS, Filter.DATUM_START_VON,
        Filter.DATUM_START_BIS);
  }

  @Override
  public DBIterator<Projekt> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    DBIterator<Projekt> projekte = Einstellungen.getDBService()
        .createList(Projekt.class);
    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case BEZEICHNUNG:
          projekte.addFilter("(lower(bezeichnung) like ?)",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case DATUM_START_VON:
          projekte.addFilter("startdatum >= ?", value);
          break;
        case DATUM_START_BIS:
          projekte.addFilter("startdatum <= ?", value);
          break;
        case DATUM_ENDE_VON:
          projekte.addFilter("endedatum >= ?", value);
          break;
        case DATUM_ENDE_BIS:
          projekte.addFilter("endedatum <= ?", value);
          break;
        default:
          throw new ApplicationException("Filter nicht implementiert: "
              + entry.getKey().getAnzeigeText());
      }
    }
    projekte.setOrder("ORDER BY bezeichnung");
    return projekte;
  }

  @Override
  public Class<Projekt> getType()
  {
    return Projekt.class;
  }
}
