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

import java.rmi.RemoteException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;

import de.jost_net.JVerein.gui.input.GeschlechtInput;
import de.jost_net.JVerein.io.Adressbuch.Adressaufbereitung;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.util.StringTool;
import ezvcard.VCard;
import ezvcard.parameter.AddressType;
import ezvcard.parameter.EmailType;
import ezvcard.parameter.TelephoneType;
import ezvcard.property.Address;
import ezvcard.property.Birthday;
import ezvcard.property.Gender;
import ezvcard.property.Kind;
import ezvcard.property.Revision;
import ezvcard.property.StructuredName;
import ezvcard.property.Uid;

public class VCardTool
{

  public static VCard[] getVCards(ArrayList<Mitglied> mitglieder)
      throws RemoteException
  {
    ArrayList<VCard> ret = new ArrayList<>();

    for (Mitglied m : mitglieder)
    {
      VCard vcard = new VCard();

      vcard.setKind(Kind.individual());

      Date geburtsdatum = m.getGeburtsdatum();
      if (geburtsdatum != null)
      {
        // Aus der DB kommt zur Laufzeit ein java.sql.Date (Unterklasse von
        // java.util.Date), dessen toInstant() immer eine
        // UnsupportedOperationException wirft. getTime() geht bei beiden.
        Birthday bd = new Birthday(Instant.ofEpochMilli(geburtsdatum.getTime())
            .atZone(ZoneId.systemDefault()).toLocalDate());
        vcard.setBirthday(bd);
      }

      String geschlecht = m.getGeschlecht();
      if (GeschlechtInput.MAENNLICH.equalsIgnoreCase(geschlecht))
      {
        vcard.setGender(Gender.male());
      }
      else if (GeschlechtInput.WEIBLICH.equalsIgnoreCase(geschlecht))
      {
        vcard.setGender(Gender.female());
      }
      else if (GeschlechtInput.OHNEANGABE.equalsIgnoreCase(geschlecht))
      {
        vcard.setGender(Gender.other());
      }

      if ("n".equalsIgnoreCase(m.getPersonenart()))
      {
        StructuredName n = new StructuredName();
        n.setFamily(m.getName());
        n.setGiven(m.getVorname());
        vcard.setStructuredName(n);
      }

      vcard.setFormattedName(Adressaufbereitung.getVornameName(m));

      Address adr = new Address();
      adr.setStreetAddress(m.getStrasse());
      adr.setLocality(m.getOrt());
      adr.setPostalCode(m.getPlz());
      adr.setCountry(m.getStaat());
      adr.setLabel(Adressaufbereitung.getAdressfeld(m));
      adr.getTypes().add(AddressType.HOME);
      vcard.addAddress(adr);

      if (!StringTool.toNotNullString(m.getTelefondienstlich()).isEmpty())
      {
        vcard.addTelephoneNumber(m.getTelefondienstlich(), TelephoneType.WORK);
      }
      if (!StringTool.toNotNullString(m.getTelefonprivat()).isEmpty())
      {
        vcard.addTelephoneNumber(m.getTelefonprivat(), TelephoneType.HOME);
      }
      if (!StringTool.toNotNullString(m.getHandy()).isEmpty())
      {
        vcard.addTelephoneNumber(m.getHandy(), TelephoneType.CELL);
      }

      if (!StringTool.toNotNullString(m.getEmail()).isEmpty())
      {
        vcard.addEmail(m.getEmail(), EmailType.HOME);
      }
      // vcard.setCategories("widgetphile", "biker", "vCard expert");

      Uid uid = new Uid(m.getID());
      vcard.setUid(uid);
      vcard.setRevision(Revision.now());

      ret.add(vcard);
    }
    VCard list2[] = new VCard[ret.size()];
    list2 = ret.toArray(list2);
    return list2;
  }
}
