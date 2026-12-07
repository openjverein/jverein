/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See
 * the GNU General Public License for more details.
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
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.stream.Collectors;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.Differenz;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.MailAuswahl;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.datasource.rmi.ResultSetExtractor;
import de.willuhn.util.ApplicationException;

public class SollbuchungQuery
{

  private static final Set<Filter> SUPPORTED_FILTERS = Set.of(Filter.MITGLIED,
      Filter.ZAHLER, Filter.MAIL, Filter.DIFFERENZ, Filter.DIFFERENZ_LIMIT,
      Filter.OHNE_ABBUCHER, Filter.DATUM_VON, Filter.DATUM_BIS);

  private final boolean umwandeln;

  private final Mitglied mitglied;

  private final Map<Filter, Object> filter;

  public SollbuchungQuery(Map<Filter, Object> filter, boolean umwandeln,
      Mitglied mitglied)
  {
    this.umwandeln = umwandeln;
    this.filter = filter;
    this.mitglied = mitglied;
  }

  public List<Sollbuchung> get()
      throws RemoteException, ApplicationException
  {
    for (Filter key : filter.keySet())
    {
      if (!SUPPORTED_FILTERS.contains(key))
      {
        throw new ApplicationException(
            "Filter nicht implementiert: " + key.getAnzeigeText());
      }
    }

    Date von = (Date) filter.get(Filter.DATUM_VON);
    Date bis = (Date) filter.get(Filter.DATUM_BIS);
    Differenz differenz = (Differenz) filter.get(Filter.DIFFERENZ);

    boolean keinName = filter.get(Filter.MITGLIED) == null
        && filter.get(Filter.ZAHLER) == null;
    boolean mitgliedName = filter.get(Filter.MITGLIED) != null;
    boolean zahlerName = filter.get(Filter.ZAHLER) != null;
    boolean mailFilter = filter.get(Filter.MAIL) != null;

    if (keinName && !mailFilter && differenz == null)
    {
      DBIterator<Sollbuchung> iterator = Einstellungen.getDBService()
          .createList(Sollbuchung.class);
      if (mitglied != null)
      {
        iterator.addFilter(Sollbuchung.T_MITGLIED + " = ?",
            Long.valueOf(mitglied.getID()));
      }
      if (von != null)
      {
        iterator.addFilter(Sollbuchung.T_DATUM + " >= ?", von);
      }
      if (bis != null)
      {
        iterator.addFilter(Sollbuchung.T_DATUM + " <= ?", bis);
      }
      if (Boolean.TRUE.equals(filter.get(Filter.OHNE_ABBUCHER)))
      {
        iterator.addFilter(Sollbuchung.T_ZAHLUNGSWEG + " <> ?",
            Zahlungsweg.BASISLASTSCHRIFT);
      }
      iterator.setOrder("ORDER BY " + Sollbuchung.T_DATUM + " desc");
      return materialize(iterator);
    }

    if (!keinName && !mailFilter && differenz == null)
    {
      DBIterator<Sollbuchung> iterator = Einstellungen.getDBService()
          .createList(Sollbuchung.class);
      if (mitglied != null)
      {
        iterator.addFilter(Sollbuchung.T_MITGLIED + " = ?",
            Long.valueOf(mitglied.getID()));
      }
      if (mitgliedName)
      {
        iterator.join("mitglied dasMitglied");
        iterator.addFilter("dasMitglied.id = " + Sollbuchung.T_MITGLIED);
      }
      if ((zahlerName && mitgliedName) || (zahlerName && !umwandeln))
      {
        iterator.join("mitglied derZahler");
        iterator.addFilter("derZahler.id = " + Sollbuchung.T_ZAHLER);
      }

      if (mitgliedName && zahlerName)
      {
        String mitgliedSuchname = ((String) filter.get(Filter.MITGLIED))
            .toLowerCase() + "%";
        String zahlerSuchname = ((String) filter.get(Filter.ZAHLER))
            .toLowerCase() + "%";
        iterator.addFilter(
            "((lower(dasMitglied.name) like ?) "
                + "OR (lower(dasMitglied.vorname) like ?)) AND "
                + "((lower(derZahler.name) like ?) "
                + "OR (lower(derZahler.vorname) like ?))",
            mitgliedSuchname, mitgliedSuchname, zahlerSuchname,
            zahlerSuchname);
      }
      else if (mitgliedName)
      {
        String suchname = ((String) filter.get(Filter.MITGLIED))
            .toLowerCase() + "%";
        iterator.addFilter(
            "((lower(dasMitglied.name) like ?) "
                + "OR (lower(dasMitglied.vorname) like ?))",
            suchname, suchname);
      }
      else if (zahlerName && !umwandeln)
      {
        String suchname = ((String) filter.get(Filter.ZAHLER))
            .toLowerCase() + "%";
        iterator.addFilter(
            "((lower(derZahler.name) like ?) "
                + "OR (lower(derZahler.vorname) like ?))",
            suchname, suchname);
      }
      else if (zahlerName)
      {
        List<Long> namenIds = getNamenIds((String) filter.get(Filter.ZAHLER));
        if (namenIds.isEmpty())
        {
          return new ArrayList<>();
        }
        String ids = namenIds.stream().map(String::valueOf)
            .collect(Collectors.joining(","));
        iterator.addFilter("(" + Sollbuchung.T_ZAHLER + " in (" + ids + ") OR "
            + Sollbuchung.T_MITGLIED + " in (" + ids + "))");
      }

      if (von != null)
      {
        iterator.addFilter(Sollbuchung.T_DATUM + " >= ?", von);
      }
      if (bis != null)
      {
        iterator.addFilter(Sollbuchung.T_DATUM + " <= ?", bis);
      }
      if (Boolean.TRUE.equals(filter.get(Filter.OHNE_ABBUCHER)))
      {
        iterator.addFilter(Sollbuchung.T_ZAHLUNGSWEG + " <> ?",
            Zahlungsweg.BASISLASTSCHRIFT);
      }
      iterator.setOrder("ORDER BY " + Sollbuchung.T_DATUM + " desc");
      return materialize(iterator);
    }

    boolean umgewandelterZahler = zahlerName && umwandeln && !mitgliedName;
    List<Long> namenIds = null;
    if (umgewandelterZahler)
    {
      namenIds = getNamenIds((String) filter.get(Filter.ZAHLER));
      if (namenIds.isEmpty())
      {
        return new ArrayList<>();
      }
    }

    StringBuilder sql = new StringBuilder(
        "SELECT " + Sollbuchung.TABLE_NAME_ID + ", " + Sollbuchung.T_BETRAG
            + ", SUM(buchung.betrag) FROM " + Sollbuchung.TABLE_NAME);
    if (mitgliedName)
    {
      sql.append(" JOIN mitglied dasMitglied ON (" + Sollbuchung.T_MITGLIED
          + " = dasMitglied.id)");
    }
    if ((zahlerName && mitgliedName) || (zahlerName && !umwandeln)
        || mailFilter)
    {
      sql.append(" LEFT JOIN mitglied derZahler ON (" + Sollbuchung.T_ZAHLER
          + " = derZahler.id)");
    }
    sql.append(" LEFT JOIN buchung ON " + Sollbuchung.TABLE_NAME_ID + " = "
        + Buchung.T_SOLLBUCHUNG);

    StringBuilder where = new StringBuilder();
    List<Object> parameters = new ArrayList<>();
    if (mitglied != null)
    {
      appendCondition(where, Sollbuchung.T_MITGLIED + " = ?");
      parameters.add(Long.valueOf(mitglied.getID()));
    }
    if (mitgliedName && zahlerName)
    {
      String mitgliedSuchname = ((String) filter.get(Filter.MITGLIED))
          .toLowerCase() + "%";
      String zahlerSuchname = ((String) filter.get(Filter.ZAHLER))
          .toLowerCase() + "%";
      appendCondition(where,
          "((LOWER(dasMitglied.name) LIKE ?) "
              + "OR (LOWER(dasMitglied.vorname) LIKE ?))");
      appendCondition(where,
          "((LOWER(derZahler.name) LIKE ?) "
              + "OR (LOWER(derZahler.vorname) LIKE ?))");
      parameters.add(mitgliedSuchname);
      parameters.add(mitgliedSuchname);
      parameters.add(zahlerSuchname);
      parameters.add(zahlerSuchname);
    }
    else if (mitgliedName)
    {
      String suchname = ((String) filter.get(Filter.MITGLIED))
          .toLowerCase() + "%";
      appendCondition(where,
          "((LOWER(dasMitglied.name) LIKE ?) "
              + "OR (LOWER(dasMitglied.vorname) LIKE ?))");
      parameters.add(suchname);
      parameters.add(suchname);
    }
    else if (zahlerName && !umwandeln)
    {
      String suchname = ((String) filter.get(Filter.ZAHLER))
          .toLowerCase() + "%";
      appendCondition(where,
          "((LOWER(derZahler.name) LIKE ?) "
              + "OR (LOWER(derZahler.vorname) LIKE ?))");
      parameters.add(suchname);
      parameters.add(suchname);
    }
    else if (umgewandelterZahler)
    {
      String ids = namenIds.stream().map(String::valueOf)
          .collect(Collectors.joining(","));
      appendCondition(where, "(" + Sollbuchung.T_ZAHLER + " in (" + ids
          + ") OR " + Sollbuchung.T_MITGLIED + " in (" + ids + "))");
    }
    if (von != null)
    {
      appendCondition(where, Sollbuchung.T_DATUM + " >= ?");
      parameters.add(von);
    }
    if (bis != null)
    {
      appendCondition(where, Sollbuchung.T_DATUM + " <= ?");
      parameters.add(bis);
    }
    if (Boolean.TRUE.equals(filter.get(Filter.OHNE_ABBUCHER)))
    {
      appendCondition(where, Sollbuchung.T_ZAHLUNGSWEG + " <> ?");
      parameters.add(Zahlungsweg.BASISLASTSCHRIFT);
    }
    if (mailFilter)
    {
      switch ((MailAuswahl) filter.get(Filter.MAIL))
      {
        case OHNE:
          appendCondition(where,
              "(derZahler.email IS NULL OR LENGTH(derZahler.email) = 0)");
          break;
        case MIT:
          appendCondition(where,
              "(derZahler.email IS NOT NULL AND LENGTH(derZahler.email) > 0)");
          break;
      }
    }

    if (where.length() > 0)
    {
      sql.append(" WHERE ").append(where);
    }
    sql.append(" GROUP BY " + Sollbuchung.TABLE_NAME_ID + ", "
        + Sollbuchung.T_BETRAG);

    BigDecimal limit = BigDecimal.ZERO;
    if (filter.get(Filter.DIFFERENZ_LIMIT) != null)
    {
      limit = ((BigDecimal) filter.get(Filter.DIFFERENZ_LIMIT)).abs();
    }
    if (differenz == Differenz.FEHLBETRAG)
    {
      sql.append(" HAVING CAST(COALESCE(SUM(buchung.betrag),0) "
          + "AS DECIMAL(10,2)) < " + Sollbuchung.T_BETRAG + " - "
          + limit.toString());
    }
    else if (differenz == Differenz.UEBERZAHLUNG)
    {
      sql.append(" HAVING CAST(COALESCE(SUM(buchung.betrag),0) "
          + "AS DECIMAL(10,2)) > " + Sollbuchung.T_BETRAG + " + "
          + limit.toString());
    }

    DBService service = Einstellungen.getDBService();
    @SuppressWarnings("unchecked")
    List<Long> ids = (List<Long>) service.execute(sql.toString(),
        parameters.toArray(), new ResultSetExtractor()
        {
          @Override
          public Object extract(ResultSet rs)
              throws RemoteException, SQLException
          {
            List<Long> result = new ArrayList<>();
            while (rs.next())
            {
              result.add(rs.getLong(1));
            }
            return result;
          }
        });

    if (ids.isEmpty())
    {
      return new ArrayList<>();
    }
    DBIterator<Sollbuchung> iterator = service.createList(Sollbuchung.class);
    iterator.addFilter("id in ("
        + ids.stream().map(String::valueOf).collect(Collectors.joining(","))
        + ")");
    iterator.setOrder("ORDER BY " + Sollbuchung.T_DATUM + " desc");
    return materialize(iterator);
  }

  private static void appendCondition(StringBuilder where, String condition)
  {
    if (where.length() > 0)
    {
      where.append(" AND ");
    }
    where.append(condition);
  }

  private static List<Sollbuchung> materialize(
      DBIterator<Sollbuchung> iterator) throws RemoteException
  {
    List<Sollbuchung> result = new ArrayList<>();
    while (iterator.hasNext())
    {
      result.add(iterator.next());
    }
    return result;
  }

  private static List<Long> getNamenIds(String suchname)
      throws RemoteException
  {
    DBService service = Einstellungen.getDBService();
    @SuppressWarnings("unchecked")
    List<Long> ids = (List<Long>) service.execute(
        "SELECT mitglied.id, mitglied.name, mitglied.vorname from mitglied",
        new Object[0], new ResultSetExtractor()
        {
          @Override
          public Object extract(ResultSet rs)
              throws RemoteException, SQLException
          {
            List<Long> result = new ArrayList<>();
            int maxScore = 0;
            String suchnameReduziert = reduceWord(suchname);
            while (rs.next())
            {
              long id = rs.getLong(1);
              String nachname = reduceWord(rs.getString(2));
              String vorname = reduceWord(rs.getString(3));
              int score = 0;
              StringTokenizer tokens = new StringTokenizer(suchnameReduziert,
                  " ,-");
              while (tokens.hasMoreTokens())
              {
                String token = tokens.nextToken();
                if (token.length() > 2)
                {
                  score += scoreWord(token, nachname);
                  score += scoreWord(token, vorname);
                }
              }
              if (score > maxScore)
              {
                maxScore = score;
                result.clear();
              }
              if (score == maxScore)
              {
                result.add(id);
              }
            }
            return maxScore == 0 ? new ArrayList<Long>() : result;
          }
        });
    return ids;
  }

  private static int scoreWord(String word, String in)
  {
    int score = 0;
    StringTokenizer tokens = new StringTokenizer(in, " ,-");
    while (tokens.hasMoreTokens())
    {
      String token = tokens.nextToken();
      if (token.equals(word))
      {
        score += 2;
      }
      else if (token.contains(word))
      {
        score++;
      }
    }
    return score;
  }

  private static String reduceWord(String word)
  {
    if (word == null)
    {
      return "";
    }
    return word.toLowerCase().replaceAll("ä", "a").replaceAll("ae", "a")
        .replaceAll("ö", "o").replaceAll("oe", "o").replaceAll("ü", "u")
        .replaceAll("ue", "u").replaceAll("ß", "s").replaceAll("ss", "s");
  }
}
