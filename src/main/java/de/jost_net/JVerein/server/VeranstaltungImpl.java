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

import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.jost_net.JVerein.rmi.Veranstaltungsart;
import de.jost_net.JVerein.rmi.Teilnehmer;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class VeranstaltungImpl extends AbstractJVereinDBObject
    implements Veranstaltung
{

  private static final long serialVersionUID = 380278347818535726L;

  public VeranstaltungImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "veranstaltung";
  }

  @Override
  public String getPrimaryAttribute()
  {
    try
    {
      if ((Boolean) Einstellungen
          .getEinstellung(Property.VERANSTALTUNGIDANZEIGEN))
      {
        return "bezeichnungid";
      }
    }
    catch (RemoteException e)
    {
      //
    }
    return "bezeichnung";
  }

  @Override
  protected void insertCheck() throws ApplicationException
  {
    try
    {
      if (getBezeichnung() == null || getBezeichnung().isBlank())
      {
        throw new ApplicationException("Bitte Bezeichnung eingeben!");
      }
      if (getVon() == null)
      {
        throw new ApplicationException("Bitte Von Datum eingeben!");
      }
      if (getBis() == null)
      {
        throw new ApplicationException("Bitte Bis Datum eingeben!");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Veranstaltung kann nicht gespeichert werden. Siehe system log.";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    insertCheck();
  }

  @Override
  public String getBezeichnung() throws RemoteException
  {
    return (String) getAttribute("bezeichnung");
  }

  @Override
  public void setBezeichnung(String bezeichnung) throws RemoteException
  {
    setAttribute("bezeichnung", bezeichnung);
  }

  @Override
  public Date getVon() throws RemoteException
  {
    return (Date) getAttribute("von");
  }

  @Override
  public void setVon(Date von) throws RemoteException
  {
    setAttribute("von", von);
  }

  @Override
  public Date getBis() throws RemoteException
  {
    return (Date) getAttribute("bis");
  }

  @Override
  public void setBis(Date bis) throws RemoteException
  {
    setAttribute("bis", bis);
  }

  @Override
  public String getVeranstalter() throws RemoteException
  {
    return (String) getAttribute("veranstalter");
  }

  @Override
  public void setVeranstalter(String veranstalter) throws RemoteException
  {
    setAttribute("veranstalter", veranstalter);
  }

  @Override
  public String getKommentar() throws RemoteException
  {
    return (String) getAttribute("kommentar");
  }

  @Override
  public void setKommentar(String kommentar) throws RemoteException
  {
    setAttribute("kommentar", kommentar);
  }

  @Override
  public BigDecimal getBetrag() throws RemoteException
  {
    return (BigDecimal) getAttribute("betrag");
  }

  @Override
  public void setBetrag(BigDecimal d) throws RemoteException
  {
    setAttribute("betrag", d);
  }

  @Override
  public Veranstaltungsart getArt() throws RemoteException
  {
    return (Veranstaltungsart) getAttribute("art");
  }

  @Override
  public void setArt(Long art) throws RemoteException
  {
    setAttribute("art", art);
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {
    if ("art".equals(arg0))
    {
      return Veranstaltungsart.class;
    }
    return null;
  }

  @Override
  public Object getAttributeDefault(String fieldName)
  {
    switch (fieldName)
    {
      case "veranstalter":
      case "bezeichnung":
      case "kommentar":
        return "";
      default:
        return null;
    }
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    if (fieldName.equals("bezeichnungid"))
    {
      return getBezeichnung() + " (" + getID() + ")";
    }
    return super.getAttribute(fieldName);
  }

  @Override
  public String getObjektName()
  {
    return "Veranstaltung";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Veranstaltungen";
  }

  @Override
  public Mitglied[] getMitglieder() throws RemoteException
  {
    DBIterator<Teilnehmer> teilnehmer = Einstellungen.getDBService()
        .createList(Teilnehmer.class);
    teilnehmer.addFilter("veranstaltung = ?", getID());
    Mitglied[] mitglieder = new Mitglied[teilnehmer.size()];
    int i = 0;
    while (teilnehmer.hasNext())
    {
      mitglieder[i] = ((Teilnehmer) teilnehmer.next()).getMitglied();
      i++;
    }
    return mitglieder;
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.VERANSTALTUNG_ART, Filter.VERANSTALTER,
        Filter.BEZEICHNUNG, Filter.KOMMENTAR, Filter.DATUM_VON,
        Filter.DATUM_BIS);
  }

  @Override
  public List<Veranstaltung> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    @SuppressWarnings("unchecked")
    DBIterator<Veranstaltung> veranstaltungen = getList();

    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case VERANSTALTUNG_ART:
          veranstaltungen.addFilter("art = ?",
              ((Veranstaltungsart) value).getID());
          break;
        case VERANSTALTER:
          veranstaltungen.addFilter("lower(veranstalter) like ? ",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case BEZEICHNUNG:
          veranstaltungen.addFilter("lower(bezeichnung) like ? ",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case KOMMENTAR:
          veranstaltungen.addFilter("lower(kommentar) like ? ",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case DATUM_VON:
          // Auch Veranstaltungen die nach Von Datum enden, also auch teilweise
          // in das Von/Bis Fenster fallen
          veranstaltungen.addFilter("bis >= ?)", value);
          break;
        case DATUM_BIS:
          // Auch Veranstaltungen die nach Bis Datum enden, aber noch im Von/Bis
          // Fenster beginnen
          veranstaltungen.addFilter("von <= ?", value);
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    return toList(veranstaltungen);
  }

}
