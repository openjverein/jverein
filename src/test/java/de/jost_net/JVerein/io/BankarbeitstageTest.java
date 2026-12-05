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
package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Calendar;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import de.willuhn.util.ApplicationException;

class BankarbeitstageTest
{
  @Test
  void test01() throws ApplicationException
  {
    Bankarbeitstage bat = new Bankarbeitstage();
    Calendar cal = Calendar.getInstance();
    cal.set(2013, Calendar.DECEMBER, 30);
    cal = bat.getCalendar(cal, 1);
    Calendar cal2 = Calendar.getInstance();
    cal2.set(Calendar.YEAR, 2014);
    cal2.set(Calendar.MONTH, Calendar.JANUARY);
    cal2.set(Calendar.DAY_OF_MONTH, 2);
    SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy");
    assertEquals(sdf.format(cal2.getTime()), sdf.format(cal.getTime()));
  }

  @ParameterizedTest
  @CsvSource({ "2026-11-27, 1, 2026-11-30", // Freitag: Wochenende zählt nicht
      "2026-11-28, 1, 2026-12-01", // Samstag: Start am Montag
      "2026-11-29, 1, 2026-12-01", // Sonntag: Start am Montag
      "2026-11-28, 0, 2026-11-30", // Samstag ohne Vorlauf: nächster Banktag
      "2026-11-30, 0, 2026-11-30", // Banktag ohne Vorlauf bleibt
      "2026-04-02, 1, 2026-04-07", // Karfreitag und Ostermontag zählen nicht
      "2026-04-03, 1, 2026-04-08", // Start an Karfreitag: ab Dienstag, 7.4.
      "2026-04-30, 1, 2026-05-04", // 1. Mai zählt nicht
      "2026-05-13, 1, 2026-05-15", // Christi Himmelfahrt zählt nicht
      "2026-05-14, 1, 2026-05-18", // Start an Christi Himmelfahrt: ab Freitag
      "2026-05-22, 1, 2026-05-26", // Pfingstmontag zählt nicht
      "2025-10-02, 1, 2025-10-06", // Tag der Deutschen Einheit zählt nicht
      "2026-12-22, 2, 2026-12-28", // Heiligabend zählt nicht
      "2026-12-24, 2, 2026-12-30", // Start an Heiligabend: ab Montag, 28.12.
      "2026-12-30, 2, 2027-01-05", // Silvester zählt nicht, Neujahr nicht
      "2013-12-30, 1, 2014-01-02" // Silvester zählt nicht
  })
  void zaehleTargetTageZaehltAbBanktag(LocalDate start, int anzahl,
      LocalDate erwartet)
  {
    Bankarbeitstage bat = new Bankarbeitstage();
    Calendar cal = Calendar.getInstance();
    cal.set(start.getYear(), start.getMonthValue() - 1, start.getDayOfMonth());
    assertEquals(erwartet,
        Bankarbeitstage.toLocalDate(bat.getCalendar(cal, anzahl)));
  }
}
