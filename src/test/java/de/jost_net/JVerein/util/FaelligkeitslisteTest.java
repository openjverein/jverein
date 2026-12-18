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
package de.jost_net.JVerein.util;

import static de.jost_net.JVerein.util.EinzugstermineTest.datum;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.IntervallZusatzzahlung;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.jost_net.JVerein.server.AbstractH2Test;

class FaelligkeitslisteTest extends AbstractH2Test
{
  // Montag. Frühester Einzugstag ist Mittwoch, der 2.12., Sendehorizont
  // Montag, der 7.12.
  private static final Einzugstermine TERMINE = new Einzugstermine(
      datum("2026-11-30"), 2, 3);

  private Mitglied anna;

  private Mitglied bernd;

  private Mitglied clara;

  private Mitglied dieter;

  @BeforeEach
  void setUp() throws Exception
  {
    Einstellungen.setEinstellung(Property.ZUSATZBETRAGAUSGETRETENE, false);
    Einstellungen.setEinstellung(Property.ABWEICHENDEZAHLER, false);

    anna = createSpender("Anna", Zahlungsweg.BASISLASTSCHRIFT, monate(-1));
    bernd = createSpender("Bernd", Zahlungsweg.BASISLASTSCHRIFT, monate(-1));
    clara = createSpender("Clara", Zahlungsweg.ÜBERWEISUNG, null);
    // Mandat älter als 36 Monate und noch keine Lastschrift
    dieter = createSpender("Dieter", Zahlungsweg.BASISLASTSCHRIFT,
        monate(-48));
  }

  private static Date monate(int monate)
  {
    Calendar cal = Calendar.getInstance();
    cal.add(Calendar.MONTH, monate);
    return cal.getTime();
  }

  private Mitglied createSpender(String vorname, int zahlungsweg,
      Date mandatdatum) throws Exception
  {
    Mitglied m = (Mitglied) Einstellungen.getDBService()
        .createObject(Mitglied.class, null);
    m.setMitgliedstyp(Long.valueOf(Mitgliedstyp.SPENDER));
    m.setPersonenart("N");
    m.setName("Test");
    m.setVorname(vorname);
    m.setGeschlecht("o");
    m.setStrasse("");
    m.setPlz("");
    m.setOrt("");
    m.setStaat("DE");
    m.setAdressierungszusatz("");
    m.setEintritt(datum("2020-01-01"));
    m.setZahlungsweg(zahlungsweg);
    if (mandatdatum != null)
    {
      m.setIban("DE89370400440532013000");
      m.setBic("COBADEFFXXX");
      m.setMandatID("M-" + vorname);
      m.setMandatDatum(mandatdatum);
    }
    m.store();
    return m;
  }

  private Zusatzbetrag createZusatzbetrag(Mitglied m, String betrag,
      int intervall, String start, String faelligkeit, String ende)
      throws Exception
  {
    Zusatzbetrag z = (Zusatzbetrag) Einstellungen.getDBService()
        .createObject(Zusatzbetrag.class, null);
    z.setMitglied(Integer.valueOf(m.getID()));
    z.setBetrag(new BigDecimal(betrag));
    z.setIntervall(intervall);
    z.setStartdatum(datum(start));
    z.setFaelligkeit(datum(faelligkeit));
    z.setEndedatum(ende == null ? null : datum(ende));
    z.setBuchungstext("Spende");
    z.setZahlungsweg(new Zahlungsweg(Zahlungsweg.STANDARD));
    z.setMitgliedzahltSelbst(false);
    z.store();
    return z;
  }

  private Faelligkeitsliste liste(boolean zusammenfassen) throws Exception
  {
    return new Faelligkeitsliste(
        ZusatzbetragUtil.getFaelligList(TERMINE.getSendehorizont()), TERMINE,
        zusammenfassen);
  }

  // Das Dezimaltrennzeichen hängt von der Sprache des Systems ab
  private static String betrag(String betrag)
  {
    return Einstellungen.BIGDECIMALFORMAT.format(new BigDecimal(betrag));
  }

  private Map<String, FaelligerPosten> postenNachZusatzbetrag(
      Faelligkeitsliste liste) throws Exception
  {
    Map<String, FaelligerPosten> map = new HashMap<>();
    for (FaelligerPosten p : liste.getPosten())
    {
      assertNull(map.put(p.getZusatzbetrag().getID(), p));
    }
    return map;
  }

  @Test
  @DisplayName("Ohne Zusatzbeträge ist nichts fällig")
  void leer() throws Exception
  {
    Faelligkeitsliste liste = liste(false);
    assertTrue(liste.getPosten().isEmpty());
    assertEquals(0, liste.getAnzahlAbzurechnen());
    assertEquals(0, liste.getAnzahlEinzuege());
    assertEquals("Bis 07.12.2026 ist nichts fällig.",
        liste.getZusammenfassung());
  }

  @Test
  @DisplayName("Posten bis zum Sendehorizont mit ihrem Einzugstag")
  void einzugstage() throws Exception
  {
    Zusatzbetrag freitag = createZusatzbetrag(anna, "10.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-04", "2026-12-04", null);
    Zusatzbetrag samstag = createZusatzbetrag(anna, "5.50",
        IntervallZusatzzahlung.KEIN, "2026-12-05", "2026-12-05", null);
    Zusatzbetrag horizont = createZusatzbetrag(bernd, "20.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-07", "2026-12-07", null);
    Zusatzbetrag danach = createZusatzbetrag(bernd, "30.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-08", "2026-12-08", null);
    // Die Rate vom 8.11. ist offen, die nächste liegt hinter dem Horizont
    Zusatzbetrag verspaetet = createZusatzbetrag(anna, "7.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-08", "2026-11-08", null);
    Zusatzbetrag ueberweisung = createZusatzbetrag(clara, "40.00",
        IntervallZusatzzahlung.KEIN, "2026-12-01", "2026-12-01", null);

    Faelligkeitsliste liste = liste(false);
    Map<String, FaelligerPosten> posten = postenNachZusatzbetrag(liste);

    assertEquals(5, posten.size());
    assertFalse(posten.containsKey(danach.getID()));
    assertEquals(datum("2026-12-04"),
        posten.get(freitag.getID()).getEinzugstag());
    assertEquals(datum("2026-12-07"),
        posten.get(samstag.getID()).getEinzugstag());
    assertEquals(datum("2026-12-07"),
        posten.get(horizont.getID()).getEinzugstag());
    assertEquals(datum("2026-12-02"),
        posten.get(verspaetet.getID()).getEinzugstag());
    assertEquals(datum("2026-12-02"),
        posten.get(ueberweisung.getID()).getEinzugstag());
    assertTrue(posten.get(freitag.getID()).isLastschrift());
    assertFalse(posten.get(ueberweisung.getID()).isLastschrift());
    for (FaelligerPosten p : liste.getPosten())
    {
      assertNull(p.getHinweis());
    }

    // Sortiert nach Einzugstag
    Date vorher = null;
    for (FaelligerPosten p : liste.getPosten())
    {
      assertTrue(vorher == null || !p.getEinzugstag().before(vorher));
      vorher = p.getEinzugstag();
    }

    assertEquals(5, liste.getAnzahlAbzurechnen());
    assertEquals(1, liste.getAnzahlOhneLastschrift());
    assertEquals(0, liste.getAnzahlMitHinweis());
    // Einzüge am 2., 4. und 7.12.
    assertEquals(3, liste.getAnzahlEinzuege());
    assertEquals(4, liste.getAnzahlLastschriften());
    assertEquals(0,
        new BigDecimal("42.50").compareTo(liste.getSummeLastschriften()));
    assertEquals(
        "Fällig bis 07.12.2026: 3 Einzüge, 4 Lastschriften, "
            + betrag("42.50") + " EUR, 1 Posten ohne Lastschrift",
        liste.getZusammenfassung());
  }

  @Test
  @DisplayName("Kompakte Abbuchung: eine Lastschrift je Zahler und Einzugstag")
  void zusammenfassen() throws Exception
  {
    createZusatzbetrag(anna, "10.00", IntervallZusatzzahlung.MONATLICH,
        "2026-01-04", "2026-12-04", null);
    createZusatzbetrag(anna, "5.00", IntervallZusatzzahlung.KEIN,
        "2026-12-04", "2026-12-04", null);
    createZusatzbetrag(anna, "1.00", IntervallZusatzzahlung.KEIN,
        "2026-12-07", "2026-12-07", null);
    createZusatzbetrag(bernd, "20.00", IntervallZusatzzahlung.KEIN,
        "2026-12-04", "2026-12-04", null);

    Faelligkeitsliste einzeln = liste(false);
    assertEquals(2, einzeln.getAnzahlEinzuege());
    assertEquals(4, einzeln.getAnzahlLastschriften());

    Faelligkeitsliste kompakt = liste(true);
    assertEquals(4, kompakt.getAnzahlAbzurechnen());
    assertEquals(2, kompakt.getAnzahlEinzuege());
    assertEquals(3, kompakt.getAnzahlLastschriften());
    assertEquals(0,
        new BigDecimal("36.00").compareTo(kompakt.getSummeLastschriften()));
  }

  @Test
  @DisplayName("Fehlerhafter Zahler und mehrfach überfällig: Hinweis, nicht mitgezählt")
  void hinweise() throws Exception
  {
    Zusatzbetrag ok = createZusatzbetrag(anna, "10.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-04", "2026-12-04", null);
    Zusatzbetrag altesMandat = createZusatzbetrag(dieter, "15.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-03", "2026-12-03", null);
    // Die Rate vom 5.11. ist offen, die vom 5.12. liegt vor dem Horizont
    Zusatzbetrag mehrfach = createZusatzbetrag(bernd, "20.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-05", "2026-11-05", null);
    // Die nächste Rate fiele auf das Endedatum und wird nicht abgerechnet
    Zusatzbetrag letzteRate = createZusatzbetrag(bernd, "25.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-03", "2026-11-03",
        "2026-12-03");
    // Überweisung: Der Zahler wird nicht geprüft
    Zusatzbetrag ueberweisung = createZusatzbetrag(clara, "40.00",
        IntervallZusatzzahlung.KEIN, "2026-12-03", "2026-12-03", null);

    Faelligkeitsliste liste = liste(false);
    Map<String, FaelligerPosten> posten = postenNachZusatzbetrag(liste);

    assertEquals(5, posten.size());
    assertNull(posten.get(ok.getID()).getHinweis());
    assertNull(posten.get(ueberweisung.getID()).getHinweis());
    assertNull(posten.get(letzteRate.getID()).getHinweis());
    assertEquals(Faelligkeitsliste.MEHRFACH_UEBERFAELLIG,
        posten.get(mehrfach.getID()).getHinweis());
    assertNotNull(posten.get(altesMandat.getID()).getHinweis());
    assertTrue(posten.get(altesMandat.getID()).getHinweis()
        .contains("älter als 36 Monate"));

    assertEquals(3, liste.getAnzahlAbzurechnen());
    assertEquals(2, liste.getAnzahlMitHinweis());
    assertEquals(1, liste.getAnzahlOhneLastschrift());
    assertEquals(2, liste.getAnzahlLastschriften());
    assertEquals(0,
        new BigDecimal("35.00").compareTo(liste.getSummeLastschriften()));
    assertEquals(
        "Fällig bis 07.12.2026: 2 Einzüge, 2 Lastschriften, "
            + betrag("35.00")
            + " EUR, 1 Posten ohne Lastschrift, 2 Posten mit Hinweis",
        liste.getZusammenfassung());
  }

  @Test
  @DisplayName("Die Liste enthält, was die Abrechnung am Einzugstag auswählt")
  void wieDieAbrechnung() throws Exception
  {
    createZusatzbetrag(anna, "10.00", IntervallZusatzzahlung.MONATLICH,
        "2026-01-04", "2026-12-04", null);
    createZusatzbetrag(anna, "5.50", IntervallZusatzzahlung.KEIN,
        "2026-12-05", "2026-12-05", null);
    createZusatzbetrag(bernd, "20.00", IntervallZusatzzahlung.MONATLICH,
        "2026-01-08", "2026-11-08", null);
    createZusatzbetrag(bernd, "30.00", IntervallZusatzzahlung.MONATLICH,
        "2026-01-08", "2026-12-08", null);
    // Schon ausgeführt
    Zusatzbetrag ausgefuehrt = createZusatzbetrag(clara, "40.00",
        IntervallZusatzzahlung.KEIN, "2026-12-01", "2026-12-01", null);
    ausgefuehrt.setAusfuehrung(datum("2026-12-01"));
    ausgefuehrt.store();
    // Endedatum erreicht: Die Fälligkeit ist das Endedatum
    createZusatzbetrag(clara, "50.00", IntervallZusatzzahlung.MONATLICH,
        "2026-01-03", "2026-12-03", "2026-12-03");
    // Endedatum vor dem Einzugstag: Die Abrechnung filtert die Rate aus
    createZusatzbetrag(clara, "60.00", IntervallZusatzzahlung.MONATLICH,
        "2026-01-01", "2026-11-01", "2026-12-01");
    // Endedatum nach dem Einzugstag
    Zusatzbetrag laeuft = createZusatzbetrag(clara, "70.00",
        IntervallZusatzzahlung.MONATLICH, "2026-01-03", "2026-12-03",
        "2027-01-03");
    // Fälligkeit vor dem Eintritt
    Mitglied neu = createSpender("Emil", Zahlungsweg.ÜBERWEISUNG, null);
    neu.setEintritt(datum("2026-12-06"));
    neu.store();
    createZusatzbetrag(neu, "80.00", IntervallZusatzzahlung.KEIN,
        "2026-12-04", "2026-12-04", null);

    Faelligkeitsliste liste = liste(false);
    Map<String, FaelligerPosten> posten = postenNachZusatzbetrag(liste);
    assertEquals(4, posten.size());
    assertTrue(posten.containsKey(laeuft.getID()));

    TreeSet<Date> einzugstage = new TreeSet<>();
    for (FaelligerPosten p : liste.getPosten())
    {
      einzugstage.add(p.getEinzugstag());
      // Jeder Posten wird mit seinem Einzugstag als Stichtag abgerechnet
      boolean gefunden = false;
      for (Zusatzbetrag z : ZusatzbetragUtil
          .getAbrechnenList(p.getEinzugstag()))
      {
        if (z.getID().equals(p.getZusatzbetrag().getID()))
        {
          gefunden = z.isAktiv(p.getEinzugstag());
        }
      }
      assertTrue(gefunden, "Posten " + p.getZusatzbetrag().getID());
    }
    // Eine Abrechnung mit einem Einzugstag als Stichtag rechnet nur ab, was
    // mit diesem oder einem früheren Einzugstag in der Liste steht
    for (Date stichtag : einzugstage)
    {
      for (Zusatzbetrag z : ZusatzbetragUtil.getAbrechnenList(stichtag))
      {
        if (z.isAktiv(stichtag))
        {
          FaelligerPosten p = posten.get(z.getID());
          assertNotNull(p, "Zusatzbetrag " + z.getID());
          assertFalse(p.getEinzugstag().after(stichtag));
        }
      }
    }
  }
}
