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
package de.jost_net.JVerein.keys;

import java.rmi.RemoteException;
import java.util.ArrayList;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.willuhn.logging.Logger;

/**
 * Abrechnungsmodi
 */
public class Abrechnungsmodi implements KeyEnum
{
  public static final int KEINBEITRAG = 0;

  public static final int ALLE = 1;

  public static final int JA = 5;

  public static final int HA = 6;

  public static final int VI = 7;

  public static final int JAHAVIMO = 8;

  public static final int JAVIMO = 9;

  public static final int HAVIMO = 10;

  public static final int VIMO = 11;

  public static final int MO = 12;

  public static final int EINGETRETENEMITGLIEDER = 99;

  public static final int ABGEMELDETEMITGLIEDER = 100;

  public static final int GUTSCHRIFT = 200;

  public static final int FORDERUNG = 201;

  public static final int ARBEITSEINSATZ = 202;

  private int abrechnungsmodus;

  public Abrechnungsmodi(int abrechnungsmodus)
  {
    this.abrechnungsmodus = abrechnungsmodus;
  }

  @Override
  public int getKey()
  {
    return abrechnungsmodus;
  }

  public String getText()
  {
    return get(abrechnungsmodus);
  }

  public static String get(int key)
  {
    switch (key)
    {
      case KEINBEITRAG:
        return "Keine Beitragsabrechnung";
      case ALLE:
        return "Mit Beitragsabrechnung";
      case MO:
        return "Monatsbeiträge";
      case VI:
        return "Vierteljährlich";
      case HA:
        return "Halbjährlich";
      case JA:
        return "Jährlich";
      case JAHAVIMO:
        return "Jahres-, Halbjahres-, Vierteljahres- und Monatsbeiträge";
      case JAVIMO:
        return "Jahres-, Vierteljahres- und Monatsbeiträge";
      case HAVIMO:
        return "Halbjahres-, Vierteljahres- und Monatsbeiträge";
      case VIMO:
        return "Vierteljahres- und Monatsbeiträge";
      case EINGETRETENEMITGLIEDER:
        return "Eingetretene Mitglieder";
      case ABGEMELDETEMITGLIEDER:
        return "Abgemeldete Mitglieder";
      case GUTSCHRIFT:
        return "Gutschrift";
      case FORDERUNG:
        return "Forderung";
      case ARBEITSEINSATZ:
        return "Abrechnung Arbeitseinsatz";
      default:
        return null;
    }
  }

  public static Abrechnungsmodi[] getArray()
  {
    try
    {
      ArrayList<Abrechnungsmodi> ret = new ArrayList<>();
      Beitragsmodel model = Beitragsmodel.getByKey(
          (Integer) Einstellungen.getEinstellung(Property.BEITRAGSMODEL));
      ret.add(new Abrechnungsmodi(KEINBEITRAG));
      if (model == Beitragsmodel.GLEICHERTERMINFUERALLE
          || model == Beitragsmodel.FLEXIBEL)
      {
        ret.add(new Abrechnungsmodi(ALLE));
      }
      if (model == Beitragsmodel.MONATLICH12631)
      {
        ret.add(new Abrechnungsmodi(MO));
        ret.add(new Abrechnungsmodi(VI));
        ret.add(new Abrechnungsmodi(HA));
        ret.add(new Abrechnungsmodi(JA));
        ret.add(new Abrechnungsmodi(JAHAVIMO));
        ret.add(new Abrechnungsmodi(JAVIMO));
        ret.add(new Abrechnungsmodi(HAVIMO));
        ret.add(new Abrechnungsmodi(VIMO));
      }
      ret.add(new Abrechnungsmodi(EINGETRETENEMITGLIEDER));
      ret.add(new Abrechnungsmodi(ABGEMELDETEMITGLIEDER));
      ret.add(new Abrechnungsmodi(GUTSCHRIFT));
      ret.add(new Abrechnungsmodi(FORDERUNG));
      if ((Boolean) Einstellungen.getEinstellung(Property.ARBEITSEINSATZ))
      {
        ret.add(new Abrechnungsmodi(ARBEITSEINSATZ));
      }
      return ret.toArray(new Abrechnungsmodi[0]);
    }
    catch (RemoteException ex)
    {
      Logger.error("Fehler beim bestimmen der Abrechnungsmodi.", ex);
      return new Abrechnungsmodi[0];
    }
  }

  @Override
  public boolean equals(Object obj)
  {
    if (obj instanceof Abrechnungsmodi)
    {
      Abrechnungsmodi v = (Abrechnungsmodi) obj;
      return (getKey() == v.getKey());
    }
    return false;
  }

  @Override
  public int hashCode()
  {
    return abrechnungsmodus;
  }

  @Override
  public String toString()
  {
    return get(abrechnungsmodus);
  }
}
