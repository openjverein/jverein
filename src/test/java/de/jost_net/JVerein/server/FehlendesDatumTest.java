/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without
 * even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not,
 * see <http://www.gnu.org/licenses/>.
 **********************************************************************/
package de.jost_net.JVerein.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.io.TestDBSupportH2Impl;
import de.jost_net.JVerein.keys.Abrechnungsausgabe;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.jost_net.JVerein.keys.HerkunftSpende;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.Projekt;
import de.jost_net.JVerein.rmi.Spendenbescheinigung;
import de.jost_net.JVerein.server.DDLTool.Updates.Update0525;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

/**
 * Ein fehlendes Datum ist null, auch in der Datenbank. Früher stand dafür der
 * 1.1.1900 (Einstellungen.NODATE).
 */
class FehlendesDatumTest extends AbstractH2Test
{
  @Test
  void spendenbescheinigungVerwendetStandardwerteFuerAdresseUndHerkunft() throws Exception
  {
    Spendenbescheinigung spb = Einstellungen.getDBService().createObject(Spendenbescheinigung.class, null);
    spb.setZeile1(null);
    assertEquals("", spb.getZeile1());
    assertEquals(HerkunftSpende.KEINEANGABEN, spb.getHerkunftSpende());
  }

  @Test
  void spendenbescheinigungMeldetFehlendenBetrag() throws Exception
  {
    SpendenbescheinigungImpl spb = mock(SpendenbescheinigungImpl.class, Mockito.CALLS_REAL_METHODS);
    Mockito.doReturn(null).when(spb).getBetrag();
    ApplicationException betrag = assertThrows(ApplicationException.class, spb::insertCheck);
    assertEquals("Betrag fehlt.", betrag.getMessage());
  }

  private static Date datum(String iso)
  {
    return Date.from(
        LocalDate.parse(iso).atStartOfDay(ZoneId.systemDefault()).toInstant());
  }

  private static LocalDate tag(Date datum)
  {
    return LocalDate.ofInstant(new Date(datum.getTime()).toInstant(),
        ZoneId.systemDefault());
  }

  private Mitglied spender(String vorname) throws Exception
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
    m.setZahlungsweg(Zahlungsweg.ÜBERWEISUNG);
    return m;
  }

  private Mitglied spenderMitMandat(String vorname, Date mandatdatum)
      throws Exception
  {
    Mitglied m = spender(vorname);
    m.setZahlungsweg(Zahlungsweg.BASISLASTSCHRIFT);
    m.setIban("DE89370400440532013000");
    m.setBic("COBADEFFXXX");
    m.setMandatID("M-" + vorname);
    m.setMandatDatum(mandatdatum);
    return m;
  }

  private Mitglied laden(Mitglied m) throws Exception
  {
    return (Mitglied) Einstellungen.getDBService().createObject(Mitglied.class,
        m.getID());
  }

  private Abrechnungslauf abrechnungslauf() throws Exception
  {
    Abrechnungslauf abrl = (Abrechnungslauf) Einstellungen.getDBService()
        .createObject(Abrechnungslauf.class, null);
    abrl.setDatum(datum("2026-12-01"));
    abrl.setAbbuchungsausgabe(Abrechnungsausgabe.HIBISCUS.getKey());
    abrl.setFaelligkeit(datum("2026-12-08"));
    abrl.setDtausdruck(false);
    abrl.setModus(Abrechnungsmodi.KEINBEITRAG);
    abrl.setStichtag(datum("2026-12-08"));
    abrl.setZahlungsgrund("Test");
    abrl.setZusatzbetraege(true);
    abrl.setAbgeschlossen(false);
    abrl.setBemerkung("");
    abrl.store();
    return abrl;
  }

  private Lastschrift lastschrift(Abrechnungslauf abrl, Mitglied m,
      Date mandatdatum) throws Exception
  {
    Lastschrift ls = (Lastschrift) Einstellungen.getDBService()
        .createObject(Lastschrift.class, null);
    ls.setAbrechnungslauf(Integer.parseInt(abrl.getID()));
    ls.setMitglied(Integer.parseInt(m.getID()));
    ls.set(m);
    ls.setBic("COBADEFFXXX");
    ls.setIban("DE89370400440532013000");
    ls.setMandatID("M-1");
    ls.setMandatDatum(mandatdatum);
    ls.setMandatSequence("RCUR");
    ls.setVerwendungszweck("Test");
    ls.setBetrag(new BigDecimal("10.00"));
    ls.store();
    return ls;
  }

  private Lastschrift laden(Lastschrift ls) throws Exception
  {
    return (Lastschrift) Einstellungen.getDBService()
        .createObject(Lastschrift.class, ls.getID());
  }

  @Test
  @DisplayName("Mitglied ohne Geburts-, Eintritts- und Mandatsdatum liefert null")
  void mitgliedOhneDaten() throws Exception
  {
    Einstellungen.setEinstellung(Property.NICHTMITGLIEDGEBURTSDATUMPFLICHT,
        false);
    Mitglied m = spender("Anna");
    m.store();

    Mitglied gelesen = laden(m);
    assertNull(gelesen.getGeburtsdatum());
    assertNull(gelesen.getEintritt());
    assertNull(gelesen.getMandatDatum());
    assertNull(gelesen.getAlter());
  }

  @Test
  @DisplayName("Mitglied ohne Eintrittsdatum gilt als angemeldet")
  void angemeldetOhneEintritt() throws Exception
  {
    Einstellungen.setEinstellung(Property.NICHTMITGLIEDGEBURTSDATUMPFLICHT,
        false);
    Mitglied m = spender("Anton");
    m.store();
    assertTrue(m.isAngemeldet(datum("2026-12-08")));

    m.setEintritt(datum("2026-12-01"));
    assertFalse(m.isAngemeldet(datum("2026-11-30")));
    assertTrue(m.isAngemeldet(datum("2026-12-01")));

    m.setEintritt((Date) null);
    m.setAustritt(datum("2026-12-05"));
    assertTrue(m.isAngemeldet(datum("2026-12-04")));
    assertFalse(m.isAngemeldet(datum("2026-12-05")));
  }

  @Test
  @DisplayName("Fehlendes Geburtsdatum wird bei Pflicht abgelehnt")
  void geburtsdatumPflicht() throws Exception
  {
    Einstellungen.setEinstellung(Property.NICHTMITGLIEDGEBURTSDATUMPFLICHT,
        true);
    Mitglied m = spender("Bernd");
    ApplicationException e = assertThrows(ApplicationException.class,
        m::store);
    assertEquals("Bitte Geburtsdatum eingeben!", e.getMessage());

    m.setGeburtsdatum(datum("1980-05-17"));
    m.store();
    assertEquals(LocalDate.of(1980, 5, 17),
        tag(laden(m).getGeburtsdatum()));
  }

  @Test
  @DisplayName("Basislastschrift ohne Mandatsdatum wird abgelehnt")
  void mandatsdatumPflicht() throws Exception
  {
    Einstellungen.setEinstellung(Property.NICHTMITGLIEDGEBURTSDATUMPFLICHT,
        false);
    Mitglied m = spenderMitMandat("Clara", null);
    ApplicationException e = assertThrows(ApplicationException.class,
        m::store);
    assertEquals("Bitte Datum des Mandat eingeben!", e.getMessage());

    m.setMandatDatum(datum("2026-01-15"));
    m.store();
    assertEquals(LocalDate.of(2026, 1, 15), tag(laden(m).getMandatDatum()));
  }

  @Test
  @DisplayName("checkSEPA meldet ein fehlendes Mandatsdatum")
  void checkSepaOhneMandatsdatum() throws Exception
  {
    Einstellungen.setEinstellung(Property.NICHTMITGLIEDGEBURTSDATUMPFLICHT,
        false);
    Mitglied m = spenderMitMandat("Dieter", new Date());
    m.store();
    assertTrue(m.checkSEPA());

    m.setMandatDatum((Date) null);
    ApplicationException e = assertThrows(ApplicationException.class,
        m::checkSEPA);
    assertTrue(e.getMessage().endsWith("Es ist kein Mandat-Datum vorhanden."),
        e.getMessage());
  }

  @Test
  @DisplayName("Projekt ohne Start- und Endedatum liefert null")
  void projektOhneDaten() throws Exception
  {
    Projekt p = (Projekt) Einstellungen.getDBService()
        .createObject(Projekt.class, null);
    p.setBezeichnung("Test");
    p.store();

    Projekt gelesen = (Projekt) Einstellungen.getDBService()
        .createObject(Projekt.class, p.getID());
    assertNull(gelesen.getStartDatum());
    assertNull(gelesen.getEndeDatum());
  }

  @Test
  @DisplayName("Update 525: Der 1.1.1900 als Mandatsdatum wird beim Mitglied zu NULL und bleibt in der Lastschrift stehen")
  void update0525() throws Exception
  {
    Einstellungen.setEinstellung(Property.NICHTMITGLIEDGEBURTSDATUMPFLICHT,
        false);
    Mitglied ohne = spenderMitMandat("Frieda", datum("2026-01-15"));
    ohne.store();
    Mitglied mit = spenderMitMandat("Gustav", datum("2026-02-20"));
    mit.store();
    Abrechnungslauf abrl = abrechnungslauf();
    Lastschrift lsOhne = lastschrift(abrl, ohne, datum("2026-01-15"));
    Lastschrift lsMit = lastschrift(abrl, mit, datum("2026-02-20"));

    // Stand vor dem Update: Platzhalter in der Datenbank
    JVereinDBServiceImpl db = (JVereinDBServiceImpl) Einstellungen
        .getDBService();
    db.executeUpdate(
        "UPDATE mitglied SET mandatdatum = '1900-01-01' WHERE id = ?",
        new Object[] { ohne.getID() });
    db.executeUpdate(
        "UPDATE lastschrift SET mandatdatum = '1900-01-01' WHERE id = ?",
        new Object[] { lsOhne.getID() });
    assertEquals(LocalDate.of(1900, 1, 1), tag(laden(ohne).getMandatDatum()));
    assertEquals(LocalDate.of(1900, 1, 1),
        tag(laden(lsOhne).getMandatDatum()));

    Connection conn = db.getConnection();
    new Update0525(TestDBSupportH2Impl.class.getName(),
        mock(ProgressMonitor.class), conn).run();

    // Mitglied: Platzhalter wird zu NULL, echtes Datum bleibt
    assertNull(laden(ohne).getMandatDatum());
    assertEquals(LocalDate.of(2026, 2, 20), tag(laden(mit).getMandatDatum()));
    // Lastschrift: Der Platzhalter ging so an die Bank und bleibt stehen
    assertEquals(LocalDate.of(1900, 1, 1),
        tag(laden(lsOhne).getMandatDatum()));
    assertEquals(LocalDate.of(2026, 2, 20),
        tag(laden(lsMit).getMandatDatum()));
  }
}
