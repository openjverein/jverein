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

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.text.ParseException;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.rmi.Anfangsbestand;
import de.jost_net.JVerein.rmi.Jahresabschluss;
import de.jost_net.JVerein.rmi.Konto;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class AnfangsbestandImpl extends AbstractJVereinDBObject
    implements Anfangsbestand, IBetrag
{

  private static final long serialVersionUID = 1L;

  public AnfangsbestandImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "anfangsbestand";
  }

  @Override
  public String getPrimaryAttribute()
  {
    return "id";
  }

  @Override
  protected void deleteCheck() throws ApplicationException
  {
    try
    {
      if (getJahresabschluss() != null)
      {
        throw new ApplicationException(
            "Der Zeitraum ist bereits abgeschlossen.");
      }
    }
    catch (RemoteException e)
    {
      String msg = "Anfangsbestand kann nicht gelöscht werden. Siehe system log";
      Logger.error(msg, e);
      throw new ApplicationException(msg);
    }
  }

  @Override
  protected void insertCheck() throws ApplicationException
  {
    try
    {
      updateCheck();
      if (getDatum() == null)
      {
        throw new ApplicationException("Bitte Datum eingeben!");
      }
      if (getDatum().after(new Date()))
      {
        throw new ApplicationException("Keine Anfangsbestände in der Zukunft.");
      }
      if (getKonto() == null)
      {
        throw new ApplicationException("Kein Konto eingegeben!");
      }
      Date beginngeschaeftsjahr = new JVDateFormatTTMMJJJJ().parse(
          (String) Einstellungen.getEinstellung(Property.BEGINNGESCHAEFTSJAHR)
              + "2009");
      DBIterator<Anfangsbestand> it = Einstellungen.getDBService()
          .createList(Anfangsbestand.class);
      it.addFilter("konto = ?", new Object[] { getKonto().getID() });
      it.addFilter("datum >= ?", new Object[] { getDatum() });
      it.setOrder("order by datum desc");
      if (it.size() > 0)
      {
        Anfangsbestand anf = (Anfangsbestand) it.next();
        throw new ApplicationException(
            String.format("Datum muss nach dem %s liegen",
                new JVDateFormatTTMMJJJJ().format(anf.getDatum())));
      }
      it = Einstellungen.getDBService().createList(Anfangsbestand.class);
      it.addFilter("konto = ?", new Object[] { getKonto().getID() });
      if (it.size() == 0)
      {
        return;
      }
      Calendar cal1 = Calendar.getInstance();
      cal1.setTime(beginngeschaeftsjahr);
      Calendar cal2 = Calendar.getInstance();
      cal2.setTime(getDatum());
      if (cal1.get(Calendar.DAY_OF_MONTH) == cal2.get(Calendar.DAY_OF_MONTH)
          && cal1.get(Calendar.MONTH) == cal2.get(Calendar.MONTH))
      {
        return;
      }
      throw new ApplicationException(
          "Tag und Monat müssen mit dem Beginn des Geschäftsjahres übereinstimmen.");
    }
    catch (RemoteException e)
    {
      String msg = "Anfangsbestand kann nicht gespeichert werden. Siehe system log.";
      Logger.error(msg, e);
      throw new ApplicationException(msg);
    }
    catch (ParseException e)
    {
      throw new ApplicationException(
          "Beginn des Geschäftsjahres ist in den Einstellungen nicht gesetzt.");
    }
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    try
    {
      if (getBetrag() == null)
      {
        throw new ApplicationException("Bitte Betrag eingeben!");
      }
      Jahresabschluss ja = getJahresabschluss();
      if (ja != null)
      {
        throw new ApplicationException(
            "Der Zeitraum ist bereits abgeschlossen.");
      }
    }
    catch (RemoteException e)
    {
      String msg = "Anfangsbestand kann nicht gespeichert werden. Siehe system log.";
      Logger.error(msg, e);
      throw new ApplicationException(msg);
    }
  }

  @Override
  protected Class<?> getForeignObject(String field)
  {
    if ("konto".equals(field))
    {
      return Konto.class;
    }
    return null;
  }

  @Override
  public Konto getKonto() throws RemoteException
  {
    return (Konto) getAttribute("konto");
  }

  @Override
  public String getKontoText() throws RemoteException
  {
    return (String) getAttribute("kontotext");
  }

  @Override
  public void setKonto(Konto konto) throws RemoteException
  {
    setAttribute("konto", konto);
  }

  @Override
  public void setKontoId(String id) throws RemoteException
  {
    setAttribute("konto", id);
  }

  @Override
  public Date getDatum() throws RemoteException
  {
    return (Date) getAttribute("datum");
  }

  @Override
  public void setDatum(Date datum) throws RemoteException
  {
    setAttribute("datum", datum);
  }

  @Override
  public BigDecimal getBetrag() throws RemoteException
  {
    return (BigDecimal) getAttribute("betrag");
  }

  @Override
  public void setBetrag(BigDecimal d) throws RemoteException
  {
    setAttribute("betrag", d);
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    if (fieldName.equals("kontotext"))
    {
      return getKonto().getNummer() + " " + getKonto().getBezeichnung();
    }
    else if (fieldName.equals("nummer"))
    {
      return getKonto().getNummer();
    }
    else if (fieldName.equals("bezeichnung"))
    {
      return getKonto().getBezeichnung();
    }
    else
    {
      return super.getAttribute(fieldName);
    }
  }

  @Override
  public Jahresabschluss getJahresabschluss() throws RemoteException
  {
    DBIterator<Jahresabschluss> it = Einstellungen.getDBService()
        .createList(Jahresabschluss.class);
    it.addFilter("von <= ?", new Object[] { getDatum() });
    it.addFilter("bis >= ?", new Object[] { getDatum() });
    if (it.hasNext())
    {
      Jahresabschluss ja = (Jahresabschluss) it.next();
      return ja;
    }
    return null;
  }

  @Override
  public String getObjektName()
  {
    return "Anfangsbestand";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Anfangsbestände";
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.BEZEICHNUNG, Filter.NUMMER, Filter.DATUM_VON,
        Filter.DATUM_BIS);
  }

  @Override
  public List<Anfangsbestand> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    @SuppressWarnings("unchecked")
    DBIterator<Anfangsbestand> anfangsbestaende = getList();
    anfangsbestaende.join("konto");
    anfangsbestaende.addFilter("konto.id = anfangsbestand.konto");

    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case BEZEICHNUNG:
          anfangsbestaende.addFilter("(lower(bezeichnung) like ?)",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case NUMMER:
          anfangsbestaende.addFilter("(lower(nummer) like ?)",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case DATUM_VON:
          anfangsbestaende.addFilter("datum >= ?", value);
          break;
        case DATUM_BIS:
          anfangsbestaende.addFilter("datum <= ?", value);
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    anfangsbestaende.setOrder("ORDER BY konto, datum desc");
    return toList(anfangsbestaende);
  }

  @Override
  public Class<Anfangsbestand> getType()
  {
    return Anfangsbestand.class;
  }

}
