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
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.MailAuswahl;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.Rechnung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.ObjectNotFoundException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class SollbuchungImpl extends AbstractJVereinDBObject
    implements Sollbuchung, UnreadCounter, IBetrag
{

  private static final long serialVersionUID = -1234L;

  private BigDecimal ist = null;

  public SollbuchungImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return TABLE_NAME;
  }

  @Override
  public String getPrimaryAttribute()
  {
    return PRIMARY_ATTRIBUTE;
  }

  @Override
  protected void deleteCheck() throws ApplicationException
  {
    try
    {
      if (this.getRechnung() != null)
      {
        throw new ApplicationException(
            "Sollbuchung kann nicht gelöscht werden weil sie zu einer "
                + "Rechnung gehört!");
      }
      if (!forcedDelete && getAbrechnungslauf() != null
          && getAbrechnungslauf().getAbgeschlossen())
      {
        throw new ApplicationException(
            "Sollbuchung kann nicht gelöscht werden weil der zugehörige "
                + "Abrechnungslauf abgeschlossen ist!");
      }
    }
    catch (ObjectNotFoundException e)
    {
      // Alles ok, es gibt keine Rechnung
      // Das passiert wenn sie kurz vorher gelöscht wurde aber
      // die ID noch im Cache gespeichert ist
    }
    catch (RemoteException e)
    {
      Logger.error("Fehler", e);
      throw new ApplicationException(
          "Sollbuchung kann nicht gelöscht werden. Siehe system log.");
    }
  }

  public boolean isAbgeschlossen() throws RemoteException
  {
    if (this.getRechnung() != null || (getAbrechnungslauf() != null
        && getAbrechnungslauf().getAbgeschlossen()))
    {
      return true;
    }
    return false;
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
      if (getZahler() == null)
      {
        throw new ApplicationException("Bitte Zahler eingeben!");
      }
      if (getDatum() == null)
      {
        throw new ApplicationException("Bitte Datum eingeben!");
      }
      if (getZweck1().length() == 0)
      {
        throw new ApplicationException("Bitte Verwendungszweck eingeben!");
      }
      if (getBetrag() == null)
      {
        String fehler = "Bitte Betrag eingeben!";
        Logger.error(fehler);
        throw new ApplicationException(fehler);
      }

    }
    catch (RemoteException e)
    {
      String fehler = "Sollbuchung kann nicht gespeichert werden. Siehe system log.";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    if (!forcedUpdate)
    {
      try
      {
        if (getRechnung() != null)
        {
          throw new ApplicationException(
              "Sollbuchung kann nicht geändert werden weil sie zu einer Rechnung gehört");
        }
        if (getAbrechnungslauf() != null
            && getAbrechnungslauf().getAbgeschlossen())
        {
          throw new ApplicationException(
              "Sollbuchung kann nicht geändert werden weil der zugehörige "
                  + "Abrechnungslauf abgeschlossen ist!");
        }
      }
      catch (ObjectNotFoundException e)
      {
        // Alles ok, es gibt keine Rechnung
        // Das passiert wenn sie kurz vorher gelöscht wurde aber
        // die ID noch im Cache gespeichert ist
      }
      catch (RemoteException e)
      {
        String fehler = "Sollbuchung kann nicht gespeichert werden. Siehe system log.";
        Logger.error(fehler, e);
        throw new ApplicationException(fehler);
      }
    }
    insertCheck();
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {
    if (arg0.equals(RECHNUNG))
    {
      return Rechnung.class;
    }
    return null;
  }

  @Override
  public Abrechnungslauf getAbrechnungslauf() throws RemoteException
  {
    Object o = (Object) super.getAttribute(ABRECHNUNGSLAUF);
    if (o == null)
      return null;

    if (o instanceof Abrechnungslauf)
      return (Abrechnungslauf) o;

    Cache cache = Cache.get(Abrechnungslauf.class, true);
    return (Abrechnungslauf) cache.get(o);
  }

  @Override
  public void setAbrechnungslauf(Abrechnungslauf abrechnungslauf)
      throws RemoteException
  {
    setAttribute(ABRECHNUNGSLAUF, Integer.valueOf(abrechnungslauf.getID()));
  }

  @Override
  public Rechnung getRechnung() throws RemoteException
  {
    return (Rechnung) getAttribute(RECHNUNG);
  }

  @Override
  public void setRechnung(Rechnung rechnung) throws RemoteException
  {
    if (rechnung != null)
      setAttribute(RECHNUNG, Long.valueOf(rechnung.getID()));
    else
      setAttribute(RECHNUNG, null);
  }

  @Override
  public Mitglied getMitglied() throws RemoteException
  {
    Object o = (Object) super.getAttribute(MITGLIED);
    if (o == null)
      return null;

    if (o instanceof Mitglied)
      return (Mitglied) o;

    Cache cache = Cache.get(Mitglied.class, true);
    return (Mitglied) cache.get(o);
  }

  @Override
  public String getMitgliedId() throws RemoteException
  {
    return String.valueOf(super.getAttribute(MITGLIED));
  }

  @Override
  public void setMitglied(Mitglied mitglied) throws RemoteException
  {
    setAttribute(MITGLIED, Long.valueOf(mitglied.getID()));
  }

  @Override
  public Mitglied getZahler() throws RemoteException
  {
    Object o = (Object) super.getAttribute(ZAHLER);
    if (o == null)
    {
      return null;
    }

    if (o instanceof Mitglied)
    {
      return (Mitglied) o;
    }

    Cache cache = Cache.get(Mitglied.class, true);
    return (Mitglied) cache.get(o);
  }

  @Override
  public void setZahler(Mitglied zahler) throws RemoteException
  {
    if (zahler != null)
    {
      setAttribute(ZAHLER, Long.valueOf(zahler.getID()));
    }
    else
    {
      setAttribute(ZAHLER, null);
    }
  }

  @Override
  public Long getZahlerId() throws RemoteException
  {
    return (Long) super.getAttribute(ZAHLER);
  }

  @Override
  public void setZahlerId(Long zahlerId) throws RemoteException
  {
    setAttribute(ZAHLER, zahlerId);
  }

  @Override
  public Date getDatum() throws RemoteException
  {
    return (Date) getAttribute(DATUM);
  }

  @Override
  public void setDatum(Date datum) throws RemoteException
  {
    setAttribute(DATUM, datum);
  }

  @Override
  public String getZweck1() throws RemoteException
  {
    return (String) getAttribute(ZWECK1);
  }

  @Override
  public void setZweck1(String zweck1) throws RemoteException
  {
    setAttribute(ZWECK1, zweck1);
  }

  @Override
  public Integer getZahlungsweg() throws RemoteException
  {
    return (Integer) getAttribute(ZAHLUNGSWEG);
  }

  @Override
  public void setZahlungsweg(Integer zahlungsweg) throws RemoteException
  {
    setAttribute(ZAHLUNGSWEG, zahlungsweg);
  }

  @Override
  public BigDecimal getBetrag() throws RemoteException
  {
    return (BigDecimal) super.getAttribute(BETRAG);
  }

  @Override
  public void setBetrag(BigDecimal d) throws RemoteException
  {
    setAttribute(BETRAG, d);
  }

  @Override
  public BigDecimal getIstSumme() throws RemoteException
  {
    if (ist != null)
    {
      return ist;
    }
    ExtendedDBIterator<PseudoDBObject> summeIt = new ExtendedDBIterator<>(
        "buchung");
    summeIt.addColumn("sum(betrag) as summe");
    summeIt.addFilter(Buchung.SOLLBUCHUNG + "= ?", getID());

    ist = BigDecimal.ZERO;
    if (summeIt.hasNext())
    {
      PseudoDBObject o = summeIt.next();
      if (o != null && o.getAttribute("summe") != null)
      {
        ist = o.getBigDecimal("summe");
      }
    }
    return ist;
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    if (fieldName.equals(ISTSUMME))
    {
      return getIstSumme();
    }
    if (fieldName.equals(MITGLIED))
    {
      return getMitglied();
    }
    if (fieldName.equals(ZAHLER))
    {
      return getZahler();
    }
    if (fieldName.equals(ABRECHNUNGSLAUF))
    {
      return getAbrechnungslauf();
    }
    return super.getAttribute(fieldName);
  }

  @Override
  public ArrayList<SollbuchungPosition> getSollbuchungPositionList()
      throws RemoteException
  {
    ArrayList<SollbuchungPosition> sps = new ArrayList<>();
    DBIterator<SollbuchungPosition> it = Einstellungen.getDBService()
        .createList(SollbuchungPosition.class);
    it.addFilter("sollbuchungposition.sollbuchung = ?", getID());
    it.setOrder("ORDER BY datum");
    while (it.hasNext())
    {
      sps.add((SollbuchungPosition) it.next());
    }
    return sps;
  }

  @Override
  public List<Buchung> getBuchungList() throws RemoteException
  {
    ArrayList<Buchung> buchungen = new ArrayList<>();
    DBIterator<Buchung> it = Einstellungen.getDBService()
        .createList(Buchung.class);
    it.addFilter(Buchung.SOLLBUCHUNG + " = ?", getID());
    it.setOrder("ORDER BY datum asc");
    while (it.hasNext())
    {
      Buchung bu = it.next();
      buchungen.add(bu);
    }
    return buchungen;
  }

  @Override
  public String getObjektName()
  {
    return "Sollbuchung";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Sollbuchungen";
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.MITGLIED, Filter.ZAHLER, Filter.MAIL, Filter.DIFFERENZ,
        Filter.DIFFERENZ_LIMIT, Filter.OHNE_ABBUCHER, Filter.DATUM_VON,
        Filter.DATUM_BIS);
  }

  @Override
  public List<Sollbuchung> getList(Map<Filter, Object> filterMap)
      throws RemoteException, ApplicationException
  {
    // TODO richtige Implementierung aus SollbuchungQuery

    @SuppressWarnings("unchecked")
    DBIterator<Sollbuchung> sollbuchungIt = getList();

    boolean joinMitglied = false;
    for (Entry<Filter, Object> entry : filterMap.entrySet())
    {
      Object value = entry.getValue();

      switch (entry.getKey())
      {
        case MITGLIED:
          sollbuchungIt.addFilter("mitglied = ?", value);
          break;
        case ZAHLER:
          sollbuchungIt.addFilter("zahler = ?", value);
          break;
        case DATUM_VON:
          sollbuchungIt.addFilter("rechnung.datum >= ? ", value);
          break;
        case DATUM_BIS:
          sollbuchungIt.addFilter("rechnung.datum <= ? ", value);
          break;
        case MAIL:
          switch ((MailAuswahl) value)
          {
            case OHNE:
              joinMitglied = true;
              sollbuchungIt.addFilter(
                  "(mitglied.email is null or length(mitglied.email) = 0)");
              break;
            case MIT:
              joinMitglied = true;
              sollbuchungIt.addFilter(
                  "(mitglied.email is  not null and length(mitglied.email) > 0)");
          }
          break;
        case OHNE_ABBUCHER:
          if ((boolean) value)
          {
            sollbuchungIt.addFilter("rechnung.zahlungsweg <> ?",
                Zahlungsweg.BASISLASTSCHRIFT);
          }
          break;
        case DIFFERENZ:
          // TODO
          // BigDecimal limit = (BigDecimal)
          // filterMap.get(Filter.DIFFERENZ_LIMIT);
          // if (limit == null)
          // {
          // limit = BigDecimal.ZERO;
          // }
          // // Es ist egal ob der Betrag positiv oder negativ eingetragen
          // // wurde
          // limit = limit.abs();
          //
          // ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>(
          // Sollbuchung.TABLE_NAME);
          // it.addColumn(Sollbuchung.T_RECHNUNG + " as rid");
          // it.addColumn("sum(COALESCE(buchung.ist,0) - COALESCE("
          // + Sollbuchung.T_BETRAG + ",0) ) as dif");
          // it.leftJoin(
          // "(SELECT sum(COALESCE((betrag),0)) AS ist,"
          // + Buchung.T_SOLLBUCHUNG + " FROM buchung GROUP BY "
          // + Buchung.T_SOLLBUCHUNG + ") AS buchung",
          // Buchung.T_SOLLBUCHUNG + " = " + Sollbuchung.TABLE_NAME_ID);
          //
          // if (value == Differenz.FEHLBETRAG)
          // {
          // it.addHaving("dif < ?", limit.negate());
          // }
          // else
          // {
          // it.addHaving("dif > ?", limit);
          // }
          // it.addGroupBy(Sollbuchung.T_RECHNUNG);
          // ArrayList<String> diffIds = new ArrayList<>();
          // while (it.hasNext())
          // {
          // diffIds.add(String.valueOf(it.next().getAttribute("rid")));
          // }
          // if (diffIds.size() == 0)
          // {
          // return (DBIterator<Rechnung>) PseudoIterator
          // .fromArray(new Rechnung[] {});
          // }
          // rechnungenIt
          // .addFilter("rechnung.id in (" + String.join(",", diffIds) + ")");
          break;
        case DIFFERENZ_LIMIT:
          // Wird oben getestet
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    return toList(sollbuchungIt);
  }

  @Override
  public int getUeberfaellig() throws RemoteException
  {
    ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>(
        getTableName());

    it.join("(SELECT " + Sollbuchung.TABLE_NAME_ID
        + ", sum(buchung.betrag) AS betrag FROM " + Sollbuchung.TABLE_NAME
        + " LEFT JOIN buchung ON " + Buchung.T_SOLLBUCHUNG + "="
        + Sollbuchung.TABLE_NAME_ID + " GROUP BY " + Sollbuchung.TABLE_NAME
        + ".id) AS ist", "ist.id = " + Sollbuchung.TABLE_NAME + ".id");
    it.addFilter(
        "abs(COALESCE(ist.betrag,0) - " + getTableName() + ".betrag) >= 0.01");
    it.addFilter(getTableName() + ".datum <= ?", new Date());
    it.addColumn("count(*) as sum");
    return it.next().getInteger("sum");
  }

  @Override
  public String getMenueID()
  {
    return "OpenJVerein.Mitglieder.Sollbuchungen";
  }

  // Für Gutschrift Support
  @Override
  public Mitglied getGutschriftZahler() throws RemoteException
  {
    return getZahler();
  }

  @Override
  public void setMitglied(Integer mitglied) throws RemoteException
  {
    setAttribute(MITGLIED, mitglied);
  }
}
