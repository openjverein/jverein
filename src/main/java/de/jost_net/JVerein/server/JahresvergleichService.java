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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.util.Geschaeftsjahr;
import de.willuhn.datasource.rmi.DBIterator;

/** Datenbankzugriffe für den Geschäftsjahresvergleich. */
public final class JahresvergleichService
{
  private JahresvergleichService()
  {
  }

  public static List<Integer> getGeschaeftsjahre(int aktuellesJahr)
      throws Exception
  {
    int fruehestesJahr = aktuellesJahr;
    int spaetestesJahr = aktuellesJahr;
    DBIterator<Buchung> iterator = Einstellungen.getDBService()
        .createList(Buchung.class);
    iterator.addFilter("datum is not null");
    while (iterator.hasNext())
    {
      int jahr = new Geschaeftsjahr(iterator.next().getDatum())
          .getBeginnGeschaeftsjahrjahr();
      fruehestesJahr = Math.min(fruehestesJahr, jahr);
      spaetestesJahr = Math.max(spaetestesJahr, jahr);
    }

    List<Integer> geschaeftsjahre = new ArrayList<>();
    for (int jahr = spaetestesJahr; jahr >= fruehestesJahr; jahr--)
    {
      geschaeftsjahre.add(jahr);
    }
    if (!geschaeftsjahre.contains(aktuellesJahr - 1))
    {
      geschaeftsjahre.add(aktuellesJahr - 1);
      Collections.sort(geschaeftsjahre, Collections.reverseOrder());
    }
    return List.copyOf(geschaeftsjahre);
  }
}
