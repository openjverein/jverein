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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import de.jost_net.JVerein.keys.IntervallZusatzzahlung;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.willuhn.util.ApplicationException;

class ZusatzbetragUtilTest
{
  private static final String IBAN = "DE89370400440532013000";

  private static final String BIC = "COBADEFFXXX";

  private Zusatzbetrag zusatzbetrag(int intervall, String start,
      String faelligkeit, String ende) throws Exception
  {
    Zusatzbetrag z = mock(Zusatzbetrag.class);
    when(z.getIntervall()).thenReturn(intervall);
    when(z.getStartdatum()).thenReturn(datum(start));
    when(z.getFaelligkeit()).thenReturn(datum(faelligkeit));
    when(z.getEndedatum()).thenReturn(ende == null ? null : datum(ende));
    when(z.isAktiv(any(Date.class))).thenReturn(true);
    return z;
  }

  private Mitglied zahler(Integer zahlungsweg, String iban) throws Exception
  {
    Mitglied m = mock(Mitglied.class);
    when(m.getZahlungsweg()).thenReturn(zahlungsweg);
    when(m.getIban()).thenReturn(iban);
    when(m.getBic()).thenReturn(BIC);
    when(m.getMandatDatum()).thenReturn(datum("2026-01-01"));
    when(m.getName()).thenReturn("Test");
    when(m.getVorname()).thenReturn("Anna");
    when(m.getTitel()).thenReturn("");
    return m;
  }

  @Test
  @DisplayName("Ausgeführter einmaliger Zusatzbetrag wird nicht abgerechnet")
  void einmaligAusgefuehrt() throws Exception
  {
    Zusatzbetrag z = zusatzbetrag(IntervallZusatzzahlung.KEIN, "2026-12-01",
        "2026-12-01", null);
    assertTrue(ZusatzbetragUtil.wirdAbgerechnet(z, datum("2026-12-02")));

    when(z.getAusfuehrung()).thenReturn(datum("2026-12-01"));
    assertFalse(ZusatzbetragUtil.wirdAbgerechnet(z, datum("2026-12-02")));
  }

  @Test
  @DisplayName("Endedatum vor dem Stichtag: wird nicht abgerechnet")
  void endedatumVorStichtag() throws Exception
  {
    Zusatzbetrag z = zusatzbetrag(IntervallZusatzzahlung.MONATLICH,
        "2026-01-01", "2026-11-01", "2026-12-01");
    assertTrue(ZusatzbetragUtil.wirdAbgerechnet(z, datum("2026-11-30")));
    assertTrue(ZusatzbetragUtil.wirdAbgerechnet(z, datum("2026-12-01")));
    assertFalse(ZusatzbetragUtil.wirdAbgerechnet(z, datum("2026-12-02")));
  }

  @Test
  @DisplayName("Sonst entscheidet isAktiv")
  void isAktivEntscheidet() throws Exception
  {
    Zusatzbetrag z = zusatzbetrag(IntervallZusatzzahlung.MONATLICH,
        "2026-01-01", "2026-12-01", null);
    when(z.isAktiv(datum("2026-12-02"))).thenReturn(false);
    assertFalse(ZusatzbetragUtil.wirdAbgerechnet(z, datum("2026-12-02")));
    assertTrue(ZusatzbetragUtil.wirdAbgerechnet(z, datum("2026-12-03")));
  }

  @Test
  @DisplayName("Mehrfach überfällig: auch die nächste Fälligkeit liegt im Zeitraum")
  void mehrfachUeberfaellig() throws Exception
  {
    // Monatlich zum 8., die Rate vom 8.11. ist offen
    Zusatzbetrag z = zusatzbetrag(IntervallZusatzzahlung.MONATLICH,
        "2026-01-08", "2026-11-08", null);
    assertFalse(
        ZusatzbetragUtil.isMehrfachUeberfaellig(z, datum("2026-12-07")));
    assertTrue(
        ZusatzbetragUtil.isMehrfachUeberfaellig(z, datum("2026-12-08")));
    assertTrue(
        ZusatzbetragUtil.isMehrfachUeberfaellig(z, datum("2026-12-10")));
  }

  @Test
  @DisplayName("Nicht mehrfach überfällig: einmalig oder nächste Fälligkeit am Endedatum")
  void nichtMehrfachUeberfaellig() throws Exception
  {
    Zusatzbetrag einmalig = zusatzbetrag(IntervallZusatzzahlung.KEIN,
        "2026-11-08", "2026-11-08", null);
    assertFalse(ZusatzbetragUtil.isMehrfachUeberfaellig(einmalig,
        datum("2026-12-10")));

    // Die Rate am Endedatum wird nicht mehr abgerechnet
    Zusatzbetrag letzte = zusatzbetrag(IntervallZusatzzahlung.MONATLICH,
        "2026-01-08", "2026-11-08", "2026-12-08");
    assertFalse(
        ZusatzbetragUtil.isMehrfachUeberfaellig(letzte, datum("2026-12-10")));

    Zusatzbetrag spaeter = zusatzbetrag(IntervallZusatzzahlung.MONATLICH,
        "2026-01-08", "2026-11-08", "2027-01-08");
    assertTrue(ZusatzbetragUtil.isMehrfachUeberfaellig(spaeter,
        datum("2026-12-10")));
  }

  @Test
  @DisplayName("Mehrfach überfällig am Monatsende: Intervall zählt ab dem Startdatum")
  void mehrfachUeberfaelligMonatsende() throws Exception
  {
    Zusatzbetrag z = zusatzbetrag(IntervallZusatzzahlung.MONATLICH,
        "2026-01-31", "2026-11-30", null);
    assertFalse(
        ZusatzbetragUtil.isMehrfachUeberfaellig(z, datum("2026-12-30")));
    assertTrue(
        ZusatzbetragUtil.isMehrfachUeberfaellig(z, datum("2026-12-31")));
  }

  @Test
  @DisplayName("Zahler und Zahlungsweg eines Zusatzbetrags")
  void zahlerUndZahlungsweg() throws Exception
  {
    Mitglied mitglied = mock(Mitglied.class);
    Mitglied abweichend = zahler(Zahlungsweg.BASISLASTSCHRIFT, IBAN);
    when(mitglied.getZahler()).thenReturn(abweichend);
    Zusatzbetrag z = mock(Zusatzbetrag.class);
    when(z.getMitglied()).thenReturn(mitglied);

    when(z.getMitgliedzahltSelbst()).thenReturn(false);
    assertSame(abweichend, ZusatzbetragUtil.getZahler(z));
    when(z.getMitgliedzahltSelbst()).thenReturn(true);
    assertSame(mitglied, ZusatzbetragUtil.getZahler(z));

    when(z.getZahlungsweg()).thenReturn(new Zahlungsweg(Zahlungsweg.STANDARD));
    assertEquals(Zahlungsweg.BASISLASTSCHRIFT,
        ZusatzbetragUtil.getZahlungsweg(z, abweichend));
    when(z.getZahlungsweg())
        .thenReturn(new Zahlungsweg(Zahlungsweg.ÜBERWEISUNG));
    assertEquals(Zahlungsweg.ÜBERWEISUNG,
        ZusatzbetragUtil.getZahlungsweg(z, abweichend));
  }

  @Test
  @DisplayName("Zahler in Ordnung: kein Fehler")
  void zahlerInOrdnung() throws Exception
  {
    Mitglied m = zahler(Zahlungsweg.BASISLASTSCHRIFT, IBAN);
    assertNull(ZusatzbetragUtil.getLastschriftFehler(m));
    verify(m).checkSEPA();
  }

  @Test
  @DisplayName("Ungültiges Mandat: Meldung der Mandatsprüfung")
  void mandatUngueltig() throws Exception
  {
    Mitglied m = zahler(Zahlungsweg.BASISLASTSCHRIFT, IBAN);
    doThrow(new ApplicationException("kein Mandat")).when(m).checkSEPA();
    assertEquals("kein Mandat", ZusatzbetragUtil.getLastschriftFehler(m));
  }

  @Test
  @DisplayName("Zahler mit anderem Zahlungsweg: Mandat wird nicht geprüft, die IBAN schon")
  void andererZahlungswegDesZahlers() throws Exception
  {
    Mitglied m = zahler(Zahlungsweg.ÜBERWEISUNG, IBAN);
    doThrow(new ApplicationException("kein Mandat")).when(m).checkSEPA();
    assertNull(ZusatzbetragUtil.getLastschriftFehler(m));
    verify(m, never()).checkSEPA();

    Mitglied ohneIban = zahler(Zahlungsweg.ÜBERWEISUNG, "DE00123");
    assertTrue(ZusatzbetragUtil.getLastschriftFehler(ohneIban) != null);
  }

  @Test
  @DisplayName("Fehlendes Mandatsdatum: Fehler, auch bei anderem Zahlungsweg des Zahlers")
  void mandatsdatumFehlt() throws Exception
  {
    // Der Zusatzbetrag hat den Zahlungsweg Basislastschrift, der Zahler
    // selbst nicht: Die Mandatsprüfung entfällt, die Lastschrift scheitert
    // trotzdem am fehlenden Datum.
    Mitglied m = zahler(Zahlungsweg.ÜBERWEISUNG, IBAN);
    when(m.getMandatDatum()).thenReturn(null);
    assertEquals(
        "Für die Lastschrift fehlt das Mandat-Datum des Zahlers Test, Anna.",
        ZusatzbetragUtil.getLastschriftFehler(m));
    verify(m, never()).checkSEPA();
  }

  @Test
  @DisplayName("Mandatsdatum des Zahlers einer Lastschrift")
  void mandatsdatum() throws Exception
  {
    Mitglied m = zahler(Zahlungsweg.BASISLASTSCHRIFT, IBAN);
    assertEquals(datum("2026-01-01"), ZusatzbetragUtil.getMandatDatum(m));

    when(m.getMandatDatum()).thenReturn(null);
    assertThrows(ApplicationException.class,
        () -> ZusatzbetragUtil.getMandatDatum(m));
  }

  @Test
  @DisplayName("Ungültige IBAN: Fehler")
  void ibanUngueltig() throws Exception
  {
    Mitglied m = zahler(Zahlungsweg.BASISLASTSCHRIFT, "DE00123");
    assertTrue(ZusatzbetragUtil.getLastschriftFehler(m) != null);
  }
}
