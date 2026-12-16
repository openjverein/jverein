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
package de.jost_net.JVerein.Queries;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.Differenz;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.MailAuswahl;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.server.ExtendedDBIterator;
import de.jost_net.JVerein.server.PseudoDBObject;
import de.willuhn.datasource.pseudo.PseudoIterator;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.util.ApplicationException;

public class SollbuchungQuery
{

  private static final Set<Filter> SUPPORTED_FILTERS = Set.of(Filter.MITGLIED,
      Filter.ZAHLER, Filter.MAIL, Filter.DIFFERENZ, Filter.DIFFERENZ_LIMIT,
      Filter.OHNE_ABBUCHER, Filter.DATUM_VON, Filter.DATUM_BIS);

  public static Set<Filter> getSupportedFilters()
  {
    return SUPPORTED_FILTERS;
  }

  protected Map<Filter, Object> filter = null;

  public SollbuchungQuery(Map<Filter, Object> filter)
  {
    this.filter = filter;
  }

  @SuppressWarnings("unchecked")
  public List<Sollbuchung> get() throws RemoteException, ApplicationException
  {
    DBIterator<Sollbuchung> sollbIt = Einstellungen.getDBService()
        .createList(Sollbuchung.class);

    boolean joinZahler = false;
    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();

      switch (entry.getKey())
      {
        case MITGLIED:
          String mitgliedName = ((String) filter.get(Filter.MITGLIED))
              .toLowerCase() + "%";
          sollbIt.join("mitglied dasMitglied");
          sollbIt.addFilter("dasMitglied.id = " + Sollbuchung.T_MITGLIED);
          sollbIt.addFilter(
              "((lower(dasMitglied.name) like ?)"
                  + " OR (lower(dasMitglied.vorname) like ?))",
              new Object[] { mitgliedName, mitgliedName });

          break;
        case ZAHLER:
          joinZahler = true;
          String zahlerName = ((String) filter.get(Filter.ZAHLER)).toLowerCase()
              + "%";
          sollbIt.addFilter(
              "((lower(derZahler.name) like ?)"
                  + " OR (lower(derZahler.vorname) like ?))",
              new Object[] { zahlerName, zahlerName });
          break;
        case MAIL:
          switch ((MailAuswahl) value)
          {
            case OHNE:
              joinZahler = true;
              sollbIt.addFilter(
                  "(derZahler.email is null or length(derZahler.email) = 0)");
              break;
            case MIT:
              joinZahler = true;
              sollbIt.addFilter(
                  "(derZahler.email is not null and length(c.email) > 0)");
              break;
          }
          break;
        case DATUM_VON:
          sollbIt.addFilter(Sollbuchung.T_DATUM + " >= ?", value);
          break;
        case DATUM_BIS:
          sollbIt.addFilter(Sollbuchung.T_DATUM + " <= ?", value);
          break;
        case OHNE_ABBUCHER:
          if ((boolean) value)
          {
            sollbIt.addFilter(Sollbuchung.T_ZAHLUNGSWEG + " <> ?",
                Zahlungsweg.BASISLASTSCHRIFT);
          }
          break;
        case DIFFERENZ:
          BigDecimal limit = (BigDecimal) filter.get(Filter.DIFFERENZ_LIMIT);

          if (limit == null)
          {
            limit = BigDecimal.ZERO;
          }
          // Es ist egal ob der Betrag positiv oder negativ eingetragen wurde
          limit = limit.abs();

          ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>(
              Sollbuchung.TABLE_NAME);
          it.addColumn(Sollbuchung.TABLE_NAME_ID + " as sid");
          it.addColumn("sum(COALESCE(buchung.ist,0) - COALESCE("
              + Sollbuchung.T_BETRAG + ",0)) as dif");
          it.leftJoin(
              "(SELECT sum(COALESCE((buchung.betrag),0)) AS ist,"
                  + Buchung.T_SOLLBUCHUNG + " FROM buchung GROUP BY "
                  + Buchung.T_SOLLBUCHUNG + ") AS buchung",
              Buchung.T_SOLLBUCHUNG + " = " + Sollbuchung.TABLE_NAME_ID);

          Date von = (Date) filter.get(Filter.DATUM_VON);
          if (von != null)
          {
            it.addFilter(Sollbuchung.T_DATUM + " >= ?", von);
          }
          Date bis = (Date) filter.get(Filter.DATUM_BIS);
          if (bis != null)
          {
            it.addFilter(Sollbuchung.T_DATUM + " <= ?", bis);
          }
          if (value == Differenz.FEHLBETRAG)
          {
            it.addHaving("dif < ?", limit.negate());
          }
          else
          {
            it.addHaving("dif > ?", limit);
          }
          it.addGroupBy(Sollbuchung.TABLE_NAME_ID);
          ArrayList<String> diffIds = new ArrayList<>();
          while (it.hasNext())
          {
            diffIds.add(it.next().getAttribute("sid").toString());
          }

          if (diffIds.size() == 0)
          {
            return new ArrayList<>();
          }
          sollbIt.addFilter(
              "sollbuchung.id in (" + String.join(",", diffIds) + ")");
          break;
        case DIFFERENZ_LIMIT:
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }

    if (joinZahler)
    {
      sollbIt.join("mitglied derZahler");
      sollbIt.addFilter("derZahler.id = " + Sollbuchung.T_ZAHLER);
    }

    return PseudoIterator.asList(sollbIt);
  }

}
