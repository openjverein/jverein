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
package de.jost_net.JVerein.Queries;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.stream.Collectors;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.Differenz;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.server.ExtendedDBIterator;
import de.jost_net.JVerein.server.PseudoDBObject;
import de.willuhn.datasource.pseudo.PseudoIterator;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.datasource.rmi.ResultSetExtractor;
import de.willuhn.util.ApplicationException;

public class SollbuchungScoreQuery
{

  private static final Set<Filter> SUPPORTED_FILTERS = Set.of(Filter.ZAHLER,
      Filter.DIFFERENZ);

  public static Set<Filter> getSupportedFilters()
  {
    return SUPPORTED_FILTERS;
  }

  protected Map<Filter, Object> filter = null;

  public SollbuchungScoreQuery(Map<Filter, Object> filter)
  {
    this.filter = filter;
  }

  @SuppressWarnings("unchecked")
  public List<Sollbuchung> get() throws RemoteException, ApplicationException
  {
    for (Filter key : filter.keySet())
    {
      if (!SUPPORTED_FILTERS.contains(key))
      {
        throw new ApplicationException(
            "Filter nicht implementiert: " + key.getAnzeigeText());
      }
    }

    String zahlerName = (String) filter.get(Filter.ZAHLER);
    if (zahlerName == null || zahlerName.isEmpty())
    {
      return new ArrayList<>();
    }
    // Der Name muss umgewandelt werden, es kann mehrere Matches geben
    ArrayList<Long> namenids = getNamenIds(zahlerName.toLowerCase());
    if (namenids == null || namenids.isEmpty())
    {
      return new ArrayList<>();
    }

    DBIterator<Sollbuchung> sollbIt = Einstellungen.getDBService()
        .createList(Sollbuchung.class);
    String namenidsJoined = namenids.stream().map(String::valueOf)
        .collect(Collectors.joining(","));

    Differenz diff = (Differenz) filter.get(Filter.DIFFERENZ);
    if (diff != null)
    {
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

      it.addFilter("(" + Sollbuchung.T_ZAHLER + " in (" + namenidsJoined
          + ") OR " + Sollbuchung.T_MITGLIED + " in (" + namenidsJoined + "))");

      if (diff == Differenz.FEHLBETRAG)
      {
        it.addHaving("dif < ?", BigDecimal.ZERO);
      }
      else if (diff == Differenz.UEBERZAHLUNG)
      {
        it.addHaving("dif > ?", BigDecimal.ZERO);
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
      sollbIt
          .addFilter("sollbuchung.id in (" + String.join(",", diffIds) + ")");
    }
    else
    {
      sollbIt.addFilter("(" + Sollbuchung.T_ZAHLER + " in (" + namenidsJoined
          + ") OR " + Sollbuchung.T_MITGLIED + " in (" + namenidsJoined + "))");
    }

    return PseudoIterator.asList(sollbIt);
  }

  private ArrayList<Long> getNamenIds(final String suchname)
      throws RemoteException
  {
    DBService service = Einstellungen.getDBService();
    String sql = "SELECT  mitglied.id, mitglied.name, mitglied.vorname from mitglied";

    @SuppressWarnings("unchecked")
    ArrayList<Long> mitgliedids = (ArrayList<Long>) service.execute(sql,
        new Object[] {}, new ResultSetExtractor()
        {
          @Override
          public Object extract(ResultSet rs)
              throws RemoteException, SQLException
          {
            ArrayList<Long> ergebnis = new ArrayList<>();

            // In case the text search input is used, we calculate
            // an "equality" score for each Mitglied entry.
            // Only the entries with
            // score == maxScore will be shown.
            Integer maxScore = 0;
            String name = reduceWord(suchname);
            Long mgid = null;
            String nachname = null;
            String vorname = null;
            while (rs.next())
            {
              // Nur die ids der Mitglieder speichern
              mgid = rs.getLong(1);

              StringTokenizer tok = new StringTokenizer(name, " ,-");
              Integer score = 0;
              nachname = reduceWord(rs.getString(2));
              vorname = reduceWord(rs.getString(3));
              while (tok.hasMoreElements())
              {
                String nextToken = tok.nextToken();
                if (nextToken.length() > 2)
                {
                  score += scoreWord(nextToken, nachname);
                  score += scoreWord(nextToken, vorname);
                }
              }

              if (maxScore < score)
              {
                maxScore = score;
                // We found a Sollbuchung matching with a higher equality
                // score, so we drop all previous matches, because they were
                // less equal.
                ergebnis.clear();
              }
              else if (maxScore > score)
              {
                // This match is worse, so skip it.
                continue;
              }
              ergebnis.add(mgid);
            }
            return maxScore == 0 ? new ArrayList<Long>() : ergebnis;
          }
        });
    return mitgliedids;
  }

  private Integer scoreWord(String word, String in)
  {
    Integer wordScore = 0;
    StringTokenizer tok = new StringTokenizer(in, " ,-");

    while (tok.hasMoreElements())
    {
      String nextToken = tok.nextToken();

      // Full match is twice worth
      if (nextToken.equals(word))
      {
        wordScore += 2;
      }
      else if (nextToken.contains(word))
      {
        wordScore += 1;
      }
    }

    return wordScore;
  }

  private String reduceWord(String word)
  {
    if (word == null)
    {
      return "";
    }
    // We replace "ue" -> "u" and "ü" -> "u", because some bank institutions
    // remove the dots "ü" -> "u". So we get "u" == "ü" == "ue".
    return word.toLowerCase().replaceAll("ä", "a").replaceAll("ae", "a")
        .replaceAll("ö", "o").replaceAll("oe", "o").replaceAll("ü", "u")
        .replaceAll("ue", "u").replaceAll("ß", "s").replaceAll("ss", "s");
  }

}
