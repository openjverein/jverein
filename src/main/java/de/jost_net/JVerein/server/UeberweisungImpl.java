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
package de.jost_net.JVerein.server;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.MitgliedsArt;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.Ueberweisung;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class UeberweisungImpl extends AbstractJVereinDBObject
    implements Ueberweisung
{

  private static final long serialVersionUID = 380278347818535726L;

  public UeberweisungImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "ueberweisung";
  }

  @Override
  public String getPrimaryAttribute()
  {
    return "id";
  }

  @Override
  protected void deleteCheck() throws ApplicationException
  {
    try
    {
      if (!forcedDelete && getAbrechnungslauf() != null
          && getAbrechnungslauf().getAbgeschlossen())
      {
        throw new ApplicationException(
            "Überweisung kann nicht gelöscht werden weil der zugehörige "
                + "Abrechnungslauf abgeschlossen ist!");
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Fehler", e);
      throw new ApplicationException(
          "Überweisung kann nicht gelöscht werden. Siehe system log.");
    }
  }

  @Override
  protected void insertCheck()
  {
    //
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    if (!forcedUpdate)
    {
      try
      {
        if (getAbrechnungslauf() != null
            && getAbrechnungslauf().getAbgeschlossen())
        {
          throw new ApplicationException(
              "Überweisung kann nicht geändert werden weil der zugehörige "
                  + "Abrechnungslauf abgeschlossen ist!");
        }
      }
      catch (RemoteException e)
      {
        String fehler = "Überweisung kann nicht gespeichert werden. Siehe system log.";
        Logger.error(fehler, e);
        throw new ApplicationException(fehler);
      }
    }
    insertCheck();
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {
    if ("mitglied".equals(arg0))
    {
      return Mitglied.class;
    }

    return null;
  }

  @Override
  public Abrechnungslauf getAbrechnungslauf() throws RemoteException
  {
    Object o = super.getAttribute("abrechnungslauf");
    if (o == null)
    {
      return null;
    }

    Cache cache = Cache.get(Abrechnungslauf.class, true);
    return (Abrechnungslauf) cache.get(o);
  }

  @Override
  public void setAbrechnungslauf(int abrechnungslauf) throws RemoteException
  {
    setAttribute("abrechnungslauf", Integer.valueOf(abrechnungslauf));
  }

  @Override
  public Mitglied getMitglied() throws RemoteException
  {
    return (Mitglied) getAttribute("mitglied");
  }

  @Override
  public void setMitglied(Integer mitglied) throws RemoteException
  {
    setAttribute("mitglied", mitglied);
  }

  @Override
  public String getVerwendungszweck() throws RemoteException
  {
    return (String) getAttribute("verwendungszweck");
  }

  @Override
  public void setVerwendungszweck(String verwendungszweck)
      throws RemoteException
  {
    setAttribute("verwendungszweck", verwendungszweck);
  }

  @Override
  public String getBic() throws RemoteException
  {
    return (String) getAttribute("bic");
  }

  @Override
  public void setBic(String bic) throws RemoteException
  {
    setAttribute("bic", bic);
  }

  @Override
  public String getIban() throws RemoteException
  {
    return (String) getAttribute("iban");
  }

  @Override
  public void setIban(String iban) throws RemoteException
  {
    setAttribute("iban", iban);
  }

  @Override
  public BigDecimal getBetrag() throws RemoteException
  {
    return (BigDecimal) getAttribute("betrag");
  }

  @Override
  public void setBetrag(BigDecimal betrag) throws RemoteException
  {
    setAttribute("betrag", betrag);
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    if (fieldName.equals("faelligkeit"))
    {
      return (Date) getAbrechnungslauf().getFaelligkeit();
    }
    if (fieldName.equals("abrechnungslauf"))
    {
      return getAbrechnungslauf();
    }
    return super.getAttribute(fieldName);
  }

  @Override
  public String getObjektName()
  {
    return "Überweisung";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Überweisungen";
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.MITGLIEDART, Filter.NAME, Filter.ZWECK,
        Filter.DATUM_FAELLIGKEI_VON, Filter.DATUM_FAELLIGKEI_BIS,
        Filter.ABRECHNUNGSLAUF_AB);
  }

  @Override
  public List<Lastschrift> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    @SuppressWarnings("unchecked")
    DBIterator<Lastschrift> lastschriften = getList();
    lastschriften.join("abrechnungslauf");
    lastschriften
        .addFilter("abrechnungslauf.id = ueberweisung.abrechnungslauf");

    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case MITGLIEDART:
          lastschriften.join("mitglied");
          lastschriften.addFilter("mitglied.id = ueberweisung.mitglied");
          if (((MitgliedsArt) value).equals(MitgliedsArt.MITGLIED))
          {
            lastschriften.addFilter(
                Mitglied.MITGLIEDSTYP + " = " + Mitgliedstyp.MITGLIED);
          }
          else if (((MitgliedsArt) value).equals(MitgliedsArt.NICHT_MITGLIED))
          {
            lastschriften.addFilter(
                Mitglied.MITGLIEDSTYP + " > " + Mitgliedstyp.MITGLIED);
          }
          break;
        case NAME:
          lastschriften.addFilter("(lower(ueberweisung.name) like ?)",
              value.toString() + "%");
          break;
        case ZWECK:
          lastschriften.addFilter("(lower(verwendungszweck) like ?)",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case DATUM_FAELLIGKEI_VON:
          lastschriften.addFilter("faelligkeit >= ?", value);
          break;
        case DATUM_FAELLIGKEI_BIS:
          lastschriften.addFilter("faelligkeit <= ?", value);
          break;
        case ABRECHNUNGSLAUF_AB:
          lastschriften.addFilter("abrechnungslauf >= ?", value);
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }

    lastschriften.setOrder("ORDER BY name");
    return toList(lastschriften);
  }

}
