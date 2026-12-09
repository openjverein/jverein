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

import java.rmi.RemoteException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Jahresabschluss;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class AbrechnungslaufImpl extends AbstractJVereinDBObject
    implements Abrechnungslauf
{

  private static final long serialVersionUID = 1L;

  public AbrechnungslaufImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "abrechnungslauf";
  }

  @Override
  public String getPrimaryAttribute()
  {
    return "idtext";
  }

  @Override
  protected void deleteCheck() throws ApplicationException
  {
    if (!forcedDelete)
    {
      try
      {
        if (getAbgeschlossen())
        {
          throw new ApplicationException(
              "Abgeschlossene Abrechnungsläufe können nicht gelöscht werden!");
        }
      }
      catch (RemoteException e)
      {
        Logger.error("Fehler", e);
        String msg = "Abrechnungslauf kann nicht gelöscht werden. Siehe system log";
        throw new ApplicationException(msg);
      }
    }

    try
    {
      // Suche Buchung des Abrechnungslaufes
      DBIterator<Buchung> bit = Einstellungen.getDBService()
          .createList(Buchung.class);
      bit.addFilter("abrechnungslauf = ?", getID());
      bit.setLimit(1);
      if (bit.hasNext())
      {
        throw new ApplicationException(
            "Abrechnungslauf kann nicht gelöscht werden, er hat noch Buchungen!");
      }
      // Suche Sollbuchung des Abrechnungslaufes
      DBIterator<Sollbuchung> sit = Einstellungen.getDBService()
          .createList(Sollbuchung.class);
      sit.addFilter("abrechnungslauf = ?", getID());
      sit.setLimit(1);
      if (sit.hasNext())
      {
        throw new ApplicationException(
            "Abrechnungslauf kann nicht gelöscht werden, er hat noch Sollbuchungen!");
      }
      // Suche Lastschriften des Abrechnungslaufes
      DBIterator<Lastschrift> lit = Einstellungen.getDBService()
          .createList(Lastschrift.class);
      lit.addFilter("abrechnungslauf = ?", getID());
      lit.setLimit(1);
      if (lit.hasNext())
      {
        throw new ApplicationException(
            "Abrechnungslauf kann nicht gelöscht werden, er hat noch Lastschriften!");
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Fehler", e);
      String msg = "Abrechnungslauf kann nicht gelöscht werden. Siehe system log";
      throw new ApplicationException(msg);
    }
  }

  @Override
  protected void insertCheck()
  {
    //
  }

  @Override
  protected void updateCheck()
  {
    insertCheck();
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {
    return null;
  }

  @Override
  public Integer getNr() throws RemoteException
  {
    return Integer.valueOf(getID());
  }

  @Override
  public Date getDatum() throws RemoteException
  {
    Date d = (Date) getAttribute("datum");
    if (d == null)
    {
      return Einstellungen.NODATE;
    }
    return d;
  }

  @Override
  public void setDatum(Date datum) throws RemoteException
  {
    setAttribute("datum", datum);
  }

  @Override
  public Integer getModus() throws RemoteException
  {
    Integer modus = (Integer) getAttribute("modus");
    return modus;
  }

  @Override
  public void setModus(Integer modus) throws RemoteException
  {
    setAttribute("modus", modus);
  }

  @Override
  public Date getFaelligkeit() throws RemoteException
  {
    Date d = (Date) getAttribute("faelligkeit");
    if (d == null)
    {
      return Einstellungen.NODATE;
    }
    return d;
  }

  @Override
  public void setFaelligkeit(Date faelligkeit) throws RemoteException
  {
    setAttribute("faelligkeit", faelligkeit);
    setAttribute("faelligkeit2", faelligkeit);
  }

  @Override
  public Date getStichtag() throws RemoteException
  {
    Date d = (Date) getAttribute("stichtag");
    if (d == null)
    {
      return Einstellungen.NODATE;
    }
    return d;
  }

  @Override
  public void setStichtag(Date stichtag) throws RemoteException
  {
    setAttribute("stichtag", stichtag);
  }

  @Override
  public Date getEintrittsdatum() throws RemoteException
  {
    Date d = (Date) getAttribute("eingabedatum");
    if (d == null)
    {
      return Einstellungen.NODATE;
    }
    return d;
  }

  @Override
  public void setEingabedatum(Date eingabedatum) throws RemoteException
  {
    setAttribute("eingabedatum", eingabedatum);
  }

  @Override
  public Date getAustrittsdatum() throws RemoteException
  {
    Date d = (Date) getAttribute("austrittsdatum");
    if (d == null)
    {
      return Einstellungen.NODATE;
    }
    return d;
  }

  @Override
  public void setAustrittsdatum(Date austrittsdatum) throws RemoteException
  {
    setAttribute("austrittsdatum", austrittsdatum);
  }

  @Override
  public String getZahlungsgrund() throws RemoteException
  {
    return (String) getAttribute("zahlungsgrund");
  }

  @Override
  public void setZahlungsgrund(String zahlungsgrund) throws RemoteException
  {
    setAttribute("zahlungsgrund", zahlungsgrund);
  }

  @Override
  public Boolean getZusatzbetraege() throws RemoteException
  {
    return Util.getBoolean(getAttribute("zusatzbetraege"));
  }

  @Override
  public void setZusatzbetraege(Boolean zusatzbetraege) throws RemoteException
  {
    setAttribute("zusatzbetraege", zusatzbetraege);
  }

  @Override
  public Boolean getDtausdruck() throws RemoteException
  {
    return Util.getBoolean(getAttribute("dtausdruck"));
  }

  @Override
  public void setDtausdruck(Boolean dtausdruck) throws RemoteException
  {
    setAttribute("dtausdruck", dtausdruck);
  }

  @Override
  public Integer getAbbuchungsausgabe() throws RemoteException
  {
    Integer modus = (Integer) getAttribute("abbuchungsausgabe");
    return modus;
  }

  @Override
  public void setAbbuchungsausgabe(Integer abbuchungsausgabe)
      throws RemoteException
  {
    setAttribute("abbuchungsausgabe", abbuchungsausgabe);
  }

  /**
   * Gibt den Text zur ID aus
   */
  public String getIDText() throws RemoteException
  {
    String prefix = "";
    if ((Boolean) Einstellungen.getEinstellung(Property.ABRLABSCHLIESSEN)
        && getAbgeschlossen())
    {
      prefix = "\uD83D\uDD12 ";
    }
    return prefix + getID() + " " + "vom" + " "
        + new JVDateFormatTTMMJJJJ().format(getDatum()) + " ("
        + getZahlungsgrund() + ")";
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    if (fieldName.equals("idtext"))
    {
      return getIDText();
    }
    return super.getAttribute(fieldName);
  }

  @Override
  public Boolean getAbgeschlossen() throws RemoteException
  {
    return Util.getBoolean(getAttribute("abgeschlossen"));
  }

  @Override
  public void setAbgeschlossen(Boolean abgeschlossen) throws RemoteException
  {
    setAttribute("abgeschlossen", abgeschlossen);
  }

  @Override
  public String getBemerkung() throws RemoteException
  {
    return (String) getAttribute("bemerkung");
  }

  @Override
  public void setBemerkung(String bemerkung) throws RemoteException
  {
    setAttribute("bemerkung", bemerkung);
  }

  @Override
  public Long getHibiscusAuftragId() throws RemoteException
  {
    Number id = (Number) getAttribute("hibiscusauftrag");
    return id == null ? null : Long.valueOf(id.longValue());
  }

  @Override
  public void setHibiscusAuftragId(Long hibiscusAuftragId)
      throws RemoteException
  {
    setAttribute("hibiscusauftrag", hibiscusAuftragId);
  }

  @Override
  public Object getAttributeDefault(String fieldName)
  {
    switch (fieldName)
    {
      case "bemerkung":
        return "";
      default:
        return null;
    }
  }

  @Override
  public String getObjektName()
  {
    return "Abrechnungslauf";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Abrechnungsläufe";
  }

  @Override
  public boolean isJahrAbgeschlossen() throws RemoteException
  {
    DBIterator<Jahresabschluss> it = Einstellungen.getDBService()
        .createList(Jahresabschluss.class);
    it.addFilter("von <= ?", new Object[] { getFaelligkeit() });
    it.addFilter("bis >= ?", new Object[] { getFaelligkeit() });
    it.setLimit(1);
    return it.hasNext();
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.DATUM_VON, Filter.DATUM_BIS,
        Filter.ABRECHNUNGSLAUF_MODUS, Filter.ENTHALTENER_TEXT);
  }

  @Override
  public List<Abrechnungslauf> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    @SuppressWarnings("unchecked")
    DBIterator<Abrechnungslauf> abrechnungslaeufe = getList();
    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case DATUM_VON:
          abrechnungslaeufe.addFilter("datum >= ?", value);
          break;
        case DATUM_BIS:
          abrechnungslaeufe.addFilter("datum <= ?", value);
          break;
        case ABRECHNUNGSLAUF_MODUS:
          abrechnungslaeufe.addFilter("modus = ?",
              ((Abrechnungsmodi) value).getKey());
          break;
        case ENTHALTENER_TEXT:
          abrechnungslaeufe.addFilter("(lower(zahlungsgrund) like ?)",
              "%" + ((String) value).toLowerCase() + "%");
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    abrechnungslaeufe.setOrder("ORDER BY datum DESC");
    return toList(abrechnungslaeufe);
  }

}
