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
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.rmi.Jahresabschluss;
import de.jost_net.JVerein.rmi.Mail;
import de.jost_net.JVerein.rmi.MailAnhang;
import de.jost_net.JVerein.rmi.MailEmpfaenger;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class MailImpl extends AbstractJVereinDBObject implements Mail
{

  private static final long serialVersionUID = 1L;

  private List<MailEmpfaenger> empfaenger = null;

  private List<MailAnhang> anhang = null;

  public MailImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "mail";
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
      if (getVersand() != null)
      {
        Timestamp versand = new Timestamp(new Date().getTime());
        List<MailEmpfaenger> empfaenger = getEmpfaenger(true);
        for (MailEmpfaenger me : empfaenger)
        {
          if (me.getVersand() != null && me.getVersand().before(versand))
          {
            versand = me.getVersand();
          }
        }
        DBIterator<Jahresabschluss> it = Einstellungen.getDBService()
            .createList(Jahresabschluss.class);
        it.addFilter("von <= ?", versand);
        it.addFilter("bis >= ?", versand);
        if (it.hasNext())
        {
          throw new ApplicationException(
              "Die Mail kann nicht gelöscht werden, das zugehörige Geschäftsjahr ist bereits abgeschlossen!");
        }
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Mail kann nicht gelöscht werden. Siehe system log";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  public void insertCheck() throws ApplicationException
  {
    try
    {
      if (getBetreff() == null || getBetreff().length() == 0)
      {
        throw new ApplicationException("Bitte Betreff eingeben");
      }
      if (getTxt() == null || getTxt().length() == 0)
      {
        throw new ApplicationException("Bitte Text eingeben");
      }
      if (getTxt().length() > 10000)
      {
        throw new ApplicationException(
            "Maximale Länge des Textes 10.000 Zeichen");
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Insert check of mail failed", e);
      throw new ApplicationException(
          "Mail kann nicht gespeichert werden. Siehe system log");
    }
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    insertCheck();
    try
    {
      if (getVersand() == null && hasChanged("versand"))
      {
        throw new ApplicationException(
            "Versanddatum darf nicht gelöscht werden, die Mail wurde schon versendet!");
      }
      // Bei bereits versendeten Mails darf Betreff und Text nicht mehr editiert
      // werden
      if (getVersand() != null)
      {
        if (hasChanged("betreff"))
        {
          throw new ApplicationException(
              "Betreff darf nicht verändert werden, die Mail wurde schon versendet!");
        }
        if (hasChanged("txt"))
        {
          throw new ApplicationException(
              "Text darf nicht verändert werden, die Mail wurde schon versendet!");
        }
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Update check of mail failed", e);
      throw new ApplicationException(
          "Mail kann nicht gespeichert werden. Siehe system log");
    }
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {

    return null;
  }

  @Override
  public List<MailEmpfaenger> getEmpfaenger() throws RemoteException
  {
    return getEmpfaenger(false);
  }

  @Override
  public List<MailEmpfaenger> getEmpfaenger(boolean reload)
      throws RemoteException
  {
    if (empfaenger != null && !reload)
    {
      return empfaenger;
    }
    if (isNewObject())
    {
      empfaenger = new ArrayList<>();
      return empfaenger;
    }
    DBIterator<MailEmpfaenger> it = Einstellungen.getDBService()
        .createList(MailEmpfaenger.class);
    it.join("mitglied");
    it.addFilter("mitglied = mitglied.id");
    it.addFilter("mail = ?", getID());
    it.setOrder("order by mitglied.name, mitglied.vorname");
    empfaenger = new ArrayList<>();
    while (it.hasNext())
    {
      MailEmpfaenger me = it.next();
      empfaenger.add(me);
    }
    return empfaenger;
  }

  @Override
  public void setEmpfaenger(List<MailEmpfaenger> empfaenger)
  {
    this.empfaenger = empfaenger;
  }

  @Override
  public List<MailAnhang> getAnhang() throws RemoteException
  {
    return getAnhang(false);
  }

  @Override
  public List<MailAnhang> getAnhang(boolean reload) throws RemoteException
  {
    if (anhang != null && !reload)
    {
      return anhang;
    }
    if (isNewObject())
    {
      anhang = new ArrayList<>();
      return anhang;
    }
    DBIterator<MailAnhang> it = Einstellungen.getDBService()
        .createList(MailAnhang.class);
    it.addFilter("mail = ?", getID());

    anhang = new ArrayList<>();
    while (it.hasNext())
    {
      MailAnhang an = it.next();
      anhang.add(an);
    }
    return anhang;
  }

  @Override
  public void setAnhang(List<MailAnhang> anhang)
  {
    this.anhang = anhang;
  }

  @Override
  public String getBetreff() throws RemoteException
  {
    return (String) getAttribute("betreff");
  }

  @Override
  public void setBetreff(String betreff) throws RemoteException
  {
    setAttribute("betreff", betreff);
  }

  @Override
  public String getTxt() throws RemoteException
  {
    return (String) getAttribute("txt");
  }

  @Override
  public void setTxt(String txt) throws RemoteException
  {
    setAttribute("txt", txt);
  }

  @Override
  public Timestamp getBearbeitung() throws RemoteException
  {
    return (Timestamp) getAttribute("bearbeitung");
  }

  @Override
  public void setBearbeitung(Timestamp bearbeitung) throws RemoteException
  {
    setAttribute("bearbeitung", bearbeitung);
  }

  @Override
  public Timestamp getVersand() throws RemoteException
  {
    return (Timestamp) getAttribute("versand");
  }

  @Override
  public void setVersand(Timestamp versand) throws RemoteException
  {
    setAttribute("versand", versand);
  }

  @Override
  public Object getAttribute(String s) throws RemoteException
  {
    switch (s)
    {
      case "empfaenger":
        ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<PseudoDBObject>(
            "mailempfaenger");
        it.addFilter("mail = ?", getID());
        it.addColumn("count(id) as count");
        PseudoDBObject o = it.next();
        return o.getAttribute("count");
      case "anhaenge":
        it = new ExtendedDBIterator<PseudoDBObject>("mailanhang");
        it.addFilter("mail = ?", getID());
        it.addColumn("count(id) as count");
        o = it.next();
        return o.getAttribute("count");
      default:
        return super.getAttribute(s);
    }
  }

  @Override
  public String getObjektName()
  {
    return "Mail";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Mails";
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.MAIL_EMPFAENGER, Filter.BETREFF,
        Filter.DATUM_BEARBEITUNG_BIS, Filter.DATUM_BEARBEITUNG_VON,
        Filter.DATUM_VERSAND_VON, Filter.DATUM_VERSAND_BIS);
  }

  @Override
  public DBIterator<Mail> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    DBIterator<Mail> mails = Einstellungen.getDBService()
        .createList(Mail.class);

    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case MAIL_EMPFAENGER:
          mails.join("mailempfaenger");
          mails.addFilter("mailempfaenger.mail = mail.id");
          mails.join("mitglied");
          mails.addFilter("mitglied.id = mailempfaenger.mitglied");
          mails.addFilter("(lower(name) like ? or lower(vorname) like ?) ",
              "%" + value.toString().toLowerCase() + "%",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case BETREFF:
          mails.addFilter("(lower(betreff) like ?)",
              "%" + value.toString().toLowerCase() + "%");
          break;
        case DATUM_BEARBEITUNG_VON:
          mails.addFilter("bearbeitung >= ?", value);
          break;
        case DATUM_BEARBEITUNG_BIS:
          Calendar cal = Calendar.getInstance();
          cal.setTime((Date) value);
          cal.add(Calendar.DAY_OF_MONTH, 1);
          mails.addFilter("bearbeitung <= ?",
              new java.sql.Date(cal.getTimeInMillis()));
          break;
        case DATUM_VERSAND_VON:
          mails.addFilter("mail.versand >= ?", value);
          break;
        case DATUM_VERSAND_BIS:
          Calendar calendar = Calendar.getInstance();
          calendar.setTime((Date) value);
          calendar.add(Calendar.DAY_OF_MONTH, 1);
          mails.addFilter("mail.versand <= ?", calendar.getTime());
          break;
        default:
          throw new ApplicationException("Filter nicht implementiert: "
              + entry.getKey().getAnzeigeText());
      }
    }
    mails.setOrder("ORDER BY betreff");
    return mails;
  }

  @Override
  public Class<Mail> getType()
  {
    return Mail.class;
  }
}
