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
package de.jost_net.JVerein.Variable;

import java.rmi.RemoteException;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Kurs;
import de.jost_net.JVerein.util.Datum;

public class KursMap extends AbstractMap
{
  public Map<String, Object> getMap(Kurs kurs, Map<String, Object> inma)
      throws RemoteException
  {
    Map<String, Object> map = null;
    if (inma == null)
    {
      map = new HashMap<>();
    }
    else
    {
      map = inma;
    }
    for (KursVar var : KursVar.values())
    {
      Object value = null;
      switch (var)
      {
        case DATUM_VON_F:
          value = Datum.formatDate(kurs.getVon());
          break;
        case DATUM_BIS_F:
          value = fromDate((Date) kurs.getBis());
          break;
        case BETRAG:
          if (kurs.getBetrag() != null)
          {
            value = Einstellungen.BIGDECIMALFORMAT.format(kurs.getBetrag());
          }
          break;
        case BEZEICHNUNG:
          value = kurs.getBezeichnung();
          break;
        case VERANSTALTER:
          value = kurs.getVeranstalter();
          break;
      }
      map.put(var.getName(), value);
    }
    return map;
  }

  public static Map<String, Object> getDummyMap(Map<String, Object> inMap)
  {
    Map<String, Object> map = null;
    if (inMap == null)
    {
      map = new HashMap<>();
    }
    else
    {
      map = inMap;
    }
    for (KursVar var : KursVar.values())
    {
      Object value = null;
      switch (var)
      {
        case DATUM_VON_F:
          value = "20250101";
          break;
        case DATUM_BIS_F:
          value = "20251231";
          break;
        case BETRAG:
          value = "100,00";
          break;
        case BEZEICHNUNG:
          value = "KS-2026-01";
          break;
        case VERANSTALTER:
          value = "Dummy AG";
          break;
      }
      map.put(var.getName(), value);
    }
    return map;
  }
}
