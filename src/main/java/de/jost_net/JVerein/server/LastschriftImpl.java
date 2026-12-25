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

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.io.IAdresse;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.MitgliedsArt;
import de.jost_net.JVerein.keys.Staat;
import de.jost_net.JVerein.keys.SuchVersand;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class LastschriftImpl extends AbstractJVereinDBObject
    implements Lastschrift, IBetrag, IVersand, IMitglied
{

  private static final long serialVersionUID = 380278347818535726L;

  public LastschriftImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "lastschrift";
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
            "Lastschrift kann nicht gelöscht werden weil der zugehörige "
                + "Abrechnungslauf abgeschlossen ist!");
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Fehler", e);
      throw new ApplicationException(
          "Lastschrift kann nicht gelöscht werden. Siehe system log.");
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
              "Lastschrift kann nicht geändert werden weil der zugehörige "
                  + "Abrechnungslauf abgeschlossen ist!");
        }
      }
      catch (RemoteException e)
      {
        String fehler = "Lastschrift kann nicht gespeichert werden. Siehe system log.";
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
  public String getPersonenart() throws RemoteException
  {
    return (String) getAttribute("personenart");
  }

  @Override
  public void setPersonenart(String personenart) throws RemoteException
  {
    setAttribute("personenart", personenart);
  }

  @Override
  public String getAnrede() throws RemoteException
  {
    return (String) getAttribute("anrede");
  }

  @Override
  public void setAnrede(String anrede) throws RemoteException
  {
    setAttribute("anrede", anrede);
  }

  @Override
  public String getTitel() throws RemoteException
  {
    return (String) getAttribute("titel");
  }

  @Override
  public void setTitel(String titel) throws RemoteException
  {
    setAttribute("titel", titel);
  }

  @Override
  public String getName() throws RemoteException
  {
    return (String) getAttribute("name");
  }

  @Override
  public void setName(String name) throws RemoteException
  {
    setAttribute("name", name);
  }

  @Override
  public String getVorname() throws RemoteException
  {
    return (String) getAttribute("vorname");
  }

  @Override
  public void setVorname(String vorname) throws RemoteException
  {
    setAttribute("vorname", vorname);
  }

  @Override
  public String getStrasse() throws RemoteException
  {
    return (String) getAttribute("strasse");
  }

  @Override
  public void setStrasse(String strasse) throws RemoteException
  {
    setAttribute("strasse", strasse);
  }

  @Override
  public String getAdressierungszusatz() throws RemoteException
  {
    return (String) getAttribute("adressierungszusatz");
  }

  @Override
  public void setAdressierungszusatz(String adressierungszusatz)
      throws RemoteException
  {
    setAttribute("adressierungszusatz", adressierungszusatz);
  }

  @Override
  public String getPlz() throws RemoteException
  {
    return (String) getAttribute("plz");
  }

  @Override
  public void setPlz(String plz) throws RemoteException
  {
    setAttribute("plz", plz);
  }

  @Override
  public String getOrt() throws RemoteException
  {
    return (String) getAttribute("ort");
  }

  @Override
  public void setOrt(String ort) throws RemoteException
  {
    setAttribute("ort", ort);
  }

  @Override
  public String getStaat() throws RemoteException
  {
    return Staat.getStaat(getStaatCode());
  }

  @Override
  public String getStaatCode() throws RemoteException
  {
    String code = (String) getAttribute("staat");
    return Staat.getStaatCode(code);
  }

  @Override
  public void setStaat(String staat) throws RemoteException
  {
    setAttribute("staat", staat);
  }

  @Override
  public String getEmail() throws RemoteException
  {
    return (String) getAttribute("email");
  }

  @Override
  public void setEmail(String email) throws RemoteException
  {
    setAttribute("email", email);
  }

  @Override
  public Date getMandatDatum() throws RemoteException
  {
    return (Date) getAttribute("mandatdatum");
  }

  @Override
  public void setMandatDatum(Date mandatdatum) throws RemoteException
  {
    setAttribute("mandatdatum", mandatdatum);
  }

  @Override
  public String getMandatID() throws RemoteException
  {
    return (String) getAttribute("mandatid");
  }

  @Override
  public void setMandatID(String mandatid) throws RemoteException
  {
    setAttribute("mandatid", mandatid);
  }

  @Override
  public String getMandatSequence() throws RemoteException
  {
    return (String) getAttribute("mandatsequence");
  }

  @Override
  public void setMandatSequence(String mandatsequence) throws RemoteException
  {
    setAttribute("mandatsequence", mandatsequence);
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
  public String getGeschlecht() throws RemoteException
  {
    return (String) getAttribute("geschlecht");
  }

  @Override
  public void setGeschlecht(String geschlecht) throws RemoteException
  {
    setAttribute("geschlecht", geschlecht);
  }

  @Override
  public void set(IAdresse adr) throws RemoteException
  {
    this.setAdressierungszusatz(adr.getAdressierungszusatz());
    this.setAnrede(adr.getAnrede());
    this.setName(adr.getName());
    this.setOrt(adr.getOrt());
    this.setPersonenart(adr.getPersonenart());
    this.setPlz(adr.getPlz());
    this.setStaat(adr.getStaat());
    this.setStrasse(adr.getStrasse());
    this.setTitel(adr.getTitel());
    this.setVorname(adr.getVorname());
    this.setGeschlecht(adr.getGeschlecht());
  }

  @Override
  public void setVersanddatum(Date datum) throws RemoteException
  {
    setAttribute("versanddatum", datum);
  }

  @Override
  public Date getVersanddatum() throws RemoteException
  {
    return (Date) getAttribute("versanddatum");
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
    return "Lastschrift";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Lastschriften";
  }

  @Override
  public Integer getZahlungsweg() throws RemoteException
  {
    // Nur wegen Interface ILastschrift
    return null;
  }

  @Override
  public Date getLetzteLastschrift() throws RemoteException
  {
    // Nur wegen Interface ILastschrift
    return null;
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.MITGLIEDART, Filter.NAME, Filter.ZWECK,
        Filter.DATUM_FAELLIGKEI_VON, Filter.DATUM_FAELLIGKEI_BIS,
        Filter.ABRECHNUNGSLAUF_AB, Filter.VERSAND);
  }

  @Override
  public List<Lastschrift> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    return getList(filter, false);
  }

  public List<Lastschrift> getUeberweisungList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    return getList(filter, true);
  }

  public List<Lastschrift> getList(Map<Filter, Object> filter,
      boolean isUeberweisung) throws RemoteException, ApplicationException
  {
    DBIterator<Lastschrift> lastschriften = Einstellungen.getDBService()
        .createList(Lastschrift.class);
    lastschriften.join("abrechnungslauf");
    lastschriften.addFilter("abrechnungslauf.id = lastschrift.abrechnungslauf");
    if (isUeberweisung)
    {
      lastschriften.addFilter("abrechnungslauf.modus = ?",
          Abrechnungsmodi.GUTSCHRIFT);
    }
    else
    {
      lastschriften.addFilter("abrechnungslauf.modus != ?",
          Abrechnungsmodi.GUTSCHRIFT);
    }

    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case MITGLIEDART:
          lastschriften.join("mitglied");
          lastschriften.addFilter("mitglied.id = lastschrift.mitglied");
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
          lastschriften.addFilter("(lower(lastschrift.name) like ?)",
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
        case VERSAND:
          switch ((SuchVersand) value)
          {
            case VERSAND:
              lastschriften.addFilter("versanddatum IS NOT NULL");
              break;
            case NICHT_VERSAND:
              lastschriften.addFilter("versanddatum IS NULL");
              break;
          }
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
