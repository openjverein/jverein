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
package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.rmi.RemoteException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import de.jost_net.JVerein.gui.input.GeschlechtInput;
import de.jost_net.JVerein.rmi.Mitglied;
import ezvcard.Ezvcard;
import ezvcard.VCard;
import ezvcard.VCardVersion;
import ezvcard.parameter.AddressType;
import ezvcard.parameter.EmailType;
import ezvcard.parameter.TelephoneType;
import ezvcard.property.Address;
import ezvcard.property.Birthday;
import ezvcard.property.Email;
import ezvcard.property.Telephone;

class VCardToolTest
{
  /**
   * Schreibt die vCard in der von JVerein genutzten Version (3.0 beim QR-Code,
   * 4.0 beim Datei-Export), liest sie wieder ein und prüft die Felder. GENDER
   * fehlt hier, weil es die Eigenschaft in vCard 3.0 nicht gibt.
   */
  @ParameterizedTest
  @EnumSource(value = VCardVersion.class, names = { "V3_0", "V4_0" })
  void getVCards_natuerlichePerson_roundTripErhaeltKontaktdaten(
      VCardVersion version) throws RemoteException
  {
    Mitglied m = createMitglied("42", "n", GeschlechtInput.WEIBLICH, "Lieschen",
        "Müller");

    String text = Ezvcard.write(VCardTool.getVCards(list(m))).version(version)
        .go();
    List<VCard> vcards = Ezvcard.parse(text).all();

    assertEquals(1, vcards.size());
    VCard vcard = vcards.get(0);
    assertAll("Kopfdaten", () -> assertEquals(version, vcard.getVersion()),
        () -> assertEquals("Lieschen Müller",
            vcard.getFormattedName().getValue()),
        () -> assertEquals("Müller", vcard.getStructuredName().getFamily()),
        () -> assertEquals("Lieschen", vcard.getStructuredName().getGiven()),
        () -> assertEquals("42", vcard.getUid().getValue()),
        () -> assertNotNull(vcard.getRevision()));

    assertEquals(1, vcard.getAddresses().size());
    Address adr = vcard.getAddresses().get(0);
    assertAll("Adresse",
        () -> assertEquals("Bahnhofstr. 1", adr.getStreetAddress()),
        () -> assertEquals("12345", adr.getPostalCode()),
        () -> assertEquals("Testenhausen", adr.getLocality()),
        () -> assertEquals("Deutschland", adr.getCountry()),
        () -> assertEquals(
            "Lieschen Müller\nBahnhofstr. 1\n12345 Testenhausen\nDeutschland",
            adr.getLabel()),
        () -> assertEquals(List.of(AddressType.HOME), adr.getTypes()));

    assertEquals("WORK:0211 111|HOME:0211 222|CELL:0171 333",
        describe(vcard.getTelephoneNumbers()));

    assertEquals(1, vcard.getEmails().size());
    Email email = vcard.getEmails().get(0);
    assertAll("E-Mail",
        () -> assertEquals("lieschen@example.com", email.getValue()),
        () -> assertEquals(List.of(EmailType.HOME), email.getTypes()));
  }

  /**
   * Das Geburtsdatum kommt aus der Datenbank als {@code java.sql.Date} und muss
   * in der vCard als Datum stehen, nicht als Text.
   */
  @ParameterizedTest
  @EnumSource(value = VCardVersion.class, names = { "V3_0", "V4_0" })
  void getVCards_geburtsdatum_roundTripAlsDatum(VCardVersion version)
      throws RemoteException
  {
    Mitglied m = createMitglied("5", "n", GeschlechtInput.MAENNLICH, "Willi",
        "Wichtig");
    when(m.getGeburtsdatum())
        .thenReturn(java.sql.Date.valueOf(LocalDate.of(1980, 3, 4)));

    String text = Ezvcard.write(VCardTool.getVCards(list(m))).version(version)
        .go();
    Birthday bday = Ezvcard.parse(text).first().getBirthday();

    assertAll(() -> assertEquals(LocalDate.of(1980, 3, 4), bday.getDate()),
        () -> assertNull(bday.getText()));
  }

  @Test
  void getVCards_ohneGeburtsdatum_keinBirthday() throws RemoteException
  {
    Mitglied m = createMitglied("6", "n", GeschlechtInput.WEIBLICH, "Luise",
        "Lustig");

    VCard vcard = VCardTool.getVCards(list(m))[0];

    assertNull(vcard.getBirthday());
  }

  @ParameterizedTest
  @CsvSource({ "m, M", "w, F", "o, O" })
  void getVCards_geschlecht_setztGender(String geschlecht, String expected)
      throws RemoteException
  {
    Mitglied m = createMitglied("1", "n", geschlecht, "Willi", "Wichtig");

    VCard vcard = VCardTool.getVCards(list(m))[0];

    // getGender() liefert seit ez-vcard 0.12.3 ein LaciToken statt String
    assertEquals(expected, vcard.getGender().getGender().toString());
  }

  @Test
  void getVCards_juristischePerson_ohneStrukturiertenNamen()
      throws RemoteException
  {
    Mitglied m = createMitglied("7", "j", null, "", "Sportverein e.V.");

    VCard vcard = VCardTool.getVCards(list(m))[0];

    assertEquals("Sportverein e.V.", vcard.getFormattedName().getValue());
    assertNull(vcard.getStructuredName());
    assertNull(vcard.getGender());
  }

  /**
   * Die Spalten sind in der Datenbank nullable, {@code null} darf daher nicht
   * zu einer NullPointerException führen.
   */
  @ParameterizedTest
  @NullAndEmptySource
  void getVCards_ohneTelefonUndEmail_keineLeerenEintraege(String leer)
      throws RemoteException
  {
    Mitglied m = createMitglied("3", "n", GeschlechtInput.MAENNLICH, "Willi",
        "Wichtig");
    when(m.getTelefondienstlich()).thenReturn(leer);
    when(m.getTelefonprivat()).thenReturn(leer);
    when(m.getHandy()).thenReturn(leer);
    when(m.getEmail()).thenReturn(leer);

    VCard vcard = VCardTool.getVCards(list(m))[0];

    assertEquals(List.of(), vcard.getTelephoneNumbers());
    assertEquals(List.of(), vcard.getEmails());
  }

  @Test
  void getVCards_natuerlichePersonOhneGeschlecht_mitStrukturiertemNamen()
      throws RemoteException
  {
    Mitglied m = createMitglied("8", "n", null, "Willi", "Wichtig");

    VCard vcard = VCardTool.getVCards(list(m))[0];

    assertNull(vcard.getGender());
    assertNotNull(vcard.getStructuredName());
    assertAll(
        () -> assertEquals("Wichtig", vcard.getStructuredName().getFamily()),
        () -> assertEquals("Willi", vcard.getStructuredName().getGiven()));
  }

  @Test
  void getVCards_mehrereMitglieder_eineVCardJeMitglied() throws RemoteException
  {
    Mitglied m1 = createMitglied("1", "n", GeschlechtInput.MAENNLICH, "Willi",
        "Wichtig");
    Mitglied m2 = createMitglied("2", "n", GeschlechtInput.WEIBLICH, "Luise",
        "Lustig");

    VCard[] vcards = VCardTool.getVCards(list(m1, m2));

    assertEquals(2, vcards.length);
    assertEquals("1", vcards[0].getUid().getValue());
    assertEquals("2", vcards[1].getUid().getValue());
  }

  /**
   * Erzeugt ein Mitglied-Mock mit vollständiger Anschrift und Kontaktdaten.
   */
  private static Mitglied createMitglied(String id, String personenart,
      String geschlecht, String vorname, String name) throws RemoteException
  {
    Mitglied m = mock(Mitglied.class);
    when(m.getID()).thenReturn(id);
    when(m.getPersonenart()).thenReturn(personenart);
    when(m.getGeschlecht()).thenReturn(geschlecht);
    when(m.getVorname()).thenReturn(vorname);
    when(m.getName()).thenReturn(name);
    when(m.getStrasse()).thenReturn("Bahnhofstr. 1");
    when(m.getPlz()).thenReturn("12345");
    when(m.getOrt()).thenReturn("Testenhausen");
    when(m.getStaat()).thenReturn("Deutschland");
    when(m.getTelefondienstlich()).thenReturn("0211 111");
    when(m.getTelefonprivat()).thenReturn("0211 222");
    when(m.getHandy()).thenReturn("0171 333");
    when(m.getEmail()).thenReturn("lieschen@example.com");
    return m;
  }

  /**
   * Packt die Mitglieder in die von {@code VCardTool} erwartete Liste.
   */
  private static ArrayList<Mitglied> list(Mitglied... mitglieder)
  {
    return new ArrayList<>(List.of(mitglieder));
  }

  /**
   * Beschreibt Telefonnummern kompakt als {@code TYP:Nummer}, getrennt durch
   * {@code |}.
   */
  private static String describe(List<Telephone> telefone)
  {
    return telefone.stream()
        .map(t -> t.getTypes().stream().map(TelephoneType::getValue)
            .map(String::toUpperCase).collect(Collectors.joining(",")) + ":"
            + t.getText())
        .collect(Collectors.joining("|"));
  }
}
