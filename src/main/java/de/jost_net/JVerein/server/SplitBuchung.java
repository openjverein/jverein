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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.DBTools.DBTransaction;
import de.jost_net.JVerein.keys.SplitbuchungTyp;
import de.jost_net.JVerein.rmi.Beleg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Steuer;
import de.willuhn.datasource.BeanUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class SplitBuchung
{
  private List<Buchung> splitbuchungen = new ArrayList<>();

  // Wird nur beim Splitten von mehr als einer Buchung benötigt
  private Buchung[] hauptBuchungen = null;

  private int anzahl = 0;

  public SplitBuchung(Buchung b) throws RemoteException, ApplicationException
  {
    this(new Buchung[] { b });
  }

  /**
   * Erstellt Splitbuchungen aus allen übergebenen Buchungen nach dem gleichen
   * Muster. Die Splitbuchung muss am Ende über splitbuchung.store() gespeichert
   * werden, nicht über buchung.store()!
   * 
   * @param buchungen
   * @throws RemoteException
   * @throws ApplicationException
   */
  public SplitBuchung(Buchung[] buchungen)
      throws RemoteException, ApplicationException
  {

    if (buchungen == null || buchungen.length == 0)
    {
      throw new ApplicationException("Es wurden keine Buchungen übergeben.");
    }

    anzahl = buchungen.length;

    hauptBuchungen = buchungen;

    Buchung b = buchungen[0];

    // Wenn eine gesplittete Buchung aufgerufen wird, wird die Hauptbuchung
    // gelesen
    if (b.getSplitId() != null)
    {
      b = createNewBuchung(b.getSplitId().toString());
    }
    else
    {
      // Ansonsten eine neue Splitbuchung erstellen
      b.setSplitId(Long.valueOf(b.getID()));
      b.setSplitTyp(SplitbuchungTyp.HAUPT);
      addBuchung(b);
    }
    DBIterator<Buchung> it = getBuchungIt(b.getID());
    if (!it.hasNext())
    {
      // Wenn keine Buchung gefunden wurde, gibt es auch keine Gegenbuchung.
      // Dann wird die jetzt erstellt.
      createGegenbuchung(b);
    }
    while (it.hasNext())
    {
      addBuchung(it.next());
    }
  }

  private static DBIterator<Buchung> getBuchungIt(String id)
      throws RemoteException
  {
    DBIterator<Buchung> it = Einstellungen.getDBService()
        .createList(Buchung.class);
    it.addFilter("splitid = ?", id);
    return it;
  }

  private Buchung createNewBuchung(String id) throws RemoteException
  {
    return (Buchung) Einstellungen.getDBService().createObject(Buchung.class,
        id);
  }

  /**
   * Holt alle Buchungen die zur Splitbuchung gehören
   * 
   * @return
   */
  public List<Buchung> getBuchungen()
  {
    return new ArrayList<>(splitbuchungen);
  }

  /**
   * Die Hauptbuchung
   * 
   * @return
   * @throws ApplicationException
   * @throws RemoteException
   */
  public Buchung getMaster() throws ApplicationException, RemoteException
  {
    for (Buchung b : splitbuchungen)
    {
      if (b.getSplitTyp() != null && b.getSplitTyp() == SplitbuchungTyp.HAUPT)
      {
        return b;
      }
    }
    throw new ApplicationException("Hauptbuchung fehlt");
  }

  /**
   * Fügt der Splittbuchung eine Buchung hinzu
   * 
   * @param b
   * @throws RemoteException
   * @throws ApplicationException
   */
  public void addBuchung(Buchung b) throws RemoteException, ApplicationException
  {
    b.setSplitbuchung(this);
    for (Buchung buchung : splitbuchungen)
    {
      if (BeanUtil.equals(buchung, b))
      {
        return;
      }
    }
    splitbuchungen.add(b);
  }

  /**
   * Hollt die Summe aller Buchungen diese Typs
   * 
   * @param typ
   * @return Summe
   * @throws RemoteException
   */
  public BigDecimal getSumme(Integer typ) throws RemoteException
  {
    return getSumme(splitbuchungen, typ);
  }

  private static BigDecimal getSumme(List<Buchung> buchungen, Integer typ)
      throws RemoteException
  {
    BigDecimal summe = BigDecimal.ZERO;
    for (Buchung b : buchungen)
    {
      if (typ.equals(b.getSplitTyp()) && !b.isToDelete()
          && b.getBetrag() != null)
      {
        summe = summe.add(b.getBetrag());
      }
    }
    return summe;
  }

  /**
   * Löst die Splitbuchung auf
   * 
   * @throws RemoteException
   * @throws ApplicationException
   */
  public void aufloesen(boolean restore)
      throws RemoteException, ApplicationException
  {
    Buchung hauptbuchung = getMaster();
    try
    {
      DBTransaction.run(() -> {
        Set<Beleg> belegSet = new HashSet<>();
        for (Buchung b : splitbuchungen)
        {
          if (b.getSplitTyp() != null
              && b.getSplitTyp() == SplitbuchungTyp.HAUPT)
          {
            b.setSplitId(null);
            b.setSplitTyp(null);
            b.store();
          }
          else
          {
            try
            {
              DBIterator<Beleg> belege = b.getBelegList();
              while (belege.hasNext())
              {
                Beleg beleg = belege.next();
                // Contains geht bei RemoteObject nicht, muss über BeanUtil
                // gemacht werden
                boolean found = false;
                for (Beleg bel : belegSet)
                {
                  if (BeanUtil.equals(bel, beleg))
                  {
                    found = true;
                    break;
                  }
                }
                if (!found)
                {
                  belegSet.add(beleg);
                }
              }
              b.delete();
            }
            catch (ApplicationException ex)
            {
              throw new ApplicationException(
                  ex.getMessage() + " Bei Buchung Nr. " + b.getID());
            }
          }
        }
        // Alle Beleg der Splitbuchungen der alten Hauptbuchung zuordnen
        for (Beleg beleg : belegSet)
        {
          hauptbuchung.addBeleg(beleg);
        }

      });
      splitbuchungen.clear();
    }
    catch (Exception e)
    {
      if (restore)
      {
        // Splitbuchung neu aufbauen
        splitbuchungen = new ArrayList<>();
        hauptbuchung.setSplitId(Long.valueOf(hauptbuchung.getID()));
        hauptbuchung.setSplitTyp(SplitbuchungTyp.HAUPT);
        addBuchung(hauptbuchung);
        // Die zugehörigen Buchungen müssen noch in der BD stehen
        DBIterator<Buchung> it = getBuchungIt(hauptbuchung.getID());
        while (it.hasNext())
        {
          Buchung buchung = (Buchung) it.next();
          addBuchung(buchung);
        }
      }
      if (e instanceof ApplicationException)
      {
        throw (ApplicationException) e;
      }
      else
      {
        Logger.error("Fehler beim auflösen der Splitbuchung", e);
        throw new ApplicationException(
            "Fehler beim auflösen der Splitbuchung: " + e.getMessage());
      }
    }
  }

  /**
   * Prüft ob es eine ungespeicherte Änderung gibt
   * 
   * @return
   * @throws RemoteException
   */
  public boolean hasChanged() throws RemoteException
  {
    for (Buchung b : getBuchungen())
    {
      if (b.isChanged())
      {
        return true;
      }
    }
    return false;
  }

  /**
   * Prüft die Splitbuchung vor dem Speichern auf Fehler.
   * 
   * @throws RemoteException
   * @throws ApplicationException
   */
  public void prepareStore() throws RemoteException, ApplicationException
  {
    checkSplitbuchung(splitbuchungen);
  }

  /**
   * Prüft die Splitbuchung in der buchung enthalten ist auf konsistenz.
   * 
   * @param buchung
   * @throws RemoteException
   * @throws ApplicationException
   */
  public static void check(Buchung buchung)
      throws RemoteException, ApplicationException
  {
    if (buchung.getSplitId() == null)
    {
      throw new ApplicationException("Buchung ist keine Splitbuchung.");
    }
    DBIterator<Buchung> it = getBuchungIt(buchung.getSplitId().toString());

    List<Buchung> splitList = new ArrayList<>();
    while (it.hasNext())
    {
      Buchung b = (Buchung) it.next();
      // Bei der übergebenen Buchung das Original und nicht den Eintrag aus
      // der DB nehmen.
      if (BeanUtil.equals(buchung, b))
      {
        b = buchung;
      }
      splitList.add(b);
    }
    checkSplitbuchung(splitList);
  }

  private static void checkSplitbuchung(List<Buchung> buchungen)
      throws RemoteException, ApplicationException
  {
    if (buchungen.size() == 0) // Splitbuchungen wurden aufgelöst
    {
      return;
    }
    BigDecimal gegen = getSumme(buchungen, SplitbuchungTyp.GEGEN).negate();
    if (!getSumme(buchungen, SplitbuchungTyp.HAUPT).equals(gegen))
    {
      throw new ApplicationException(
          "Die Gegenbuchung muss den gleichen Betrag mit umgekehrtem Vorzeichen wie die Hauptbuchung haben.");
    }
    BigDecimal differenz = getSumme(buchungen, SplitbuchungTyp.HAUPT)
        .subtract(getSumme(buchungen, SplitbuchungTyp.SPLIT));
    if (differenz.signum() != 0)
    {
      throw new ApplicationException(
          "Differenz zwischen Hauptbuchung und Splitbuchungen: " + differenz);
    }

    Buchungsart ba_haupt = null;
    Buchungsart ba_gegen = null;
    Steuer steuer_haupt = null;
    Steuer steuer_gegen = null;

    for (Buchung b : buchungen)
    {
      if (b.getSplitTyp() == SplitbuchungTyp.HAUPT)
      {
        if (ba_haupt != null)
        {
          throw new ApplicationException(
              "Es sind zwei Hauptbuchungen enthalten");
        }
        ba_haupt = b.getBuchungsart();
        if (ba_haupt == null)
        {
          throw new ApplicationException(
              "Buchungsart bei der Hauptbuchung fehlt");
        }
        steuer_haupt = b.getSteuer();
      }
      if (b.getSplitTyp() == SplitbuchungTyp.GEGEN)
      {
        if (ba_gegen != null)
        {
          throw new ApplicationException(
              "Es sind zwei Gegenbuchungen enthalten");
        }
        ba_gegen = b.getBuchungsart();
        if (ba_gegen == null)
        {
          throw new ApplicationException(
              "Buchungsart bei der Gegenbuchung fehlt");
        }
        steuer_gegen = b.getSteuer();
      }
    }
    if (!ba_haupt.getNummer().equals(ba_gegen.getNummer()))
    {
      throw new ApplicationException(
          "Buchungsarten bei Haupt- und Gegenbuchung müssen identisch sein");
    }
    if ((Boolean) Einstellungen.getEinstellung(Property.STEUERINBUCHUNG)
        && ((steuer_haupt == null && steuer_gegen != null)
            || (steuer_haupt != null && !steuer_haupt.equals(steuer_gegen))))
    {
      throw new ApplicationException(
          "Steuer bei Haupt- und Gegenbuchung müssen identisch sein");
    }
  }

  /**
   * Speichert alle Buchungen der Splitbuchung
   * 
   * @throws RemoteException
   * @throws ApplicationException
   */
  public void store() throws RemoteException, ApplicationException
  {
    try
    {
      DBTransaction.run(() -> {
        prepareStore();

        // Belege von der Hauptbuchung entfernen
        Buchung haupt = getMaster();
        DBIterator<Beleg> belege = haupt.getBelegList();
        while (belege.hasNext())
        {
          haupt.removeBeleg(belege.next());
        }

        for (Buchung b : getBuchungen())
        {
          if (b.isToDelete())
          {
            b.delete();
          }
          else
          {
            b.store();
            if (SplitbuchungTyp.SPLIT == b.getSplitTyp())
            {
              // Alle Belege der Hauptbuchung der Splitbuchung zuordnen
              belege.begin();
              while (belege.hasNext())
              {
                b.addBeleg(belege.next());
              }
            }
          }
        }
        if (hauptBuchungen != null && hauptBuchungen.length > 1)
        {
          Buchung hauptBuchung = hauptBuchungen[0];

          // ggf. Zweck und Kommentar übertragen
          HashMap<Buchung, Boolean> zweckeVonHauptbuchung = new HashMap<>();
          HashMap<Buchung, Boolean> kommentareVonHauptbuchung = new HashMap<>();
          Boolean zweckVonHauptbuchung = false;
          Boolean kommentarVonHauptbuchung = false;
          for (Buchung b : getBuchungen())
          {
            zweckVonHauptbuchung = false;
            kommentarVonHauptbuchung = false;
            if (!b.isToDelete() && (b.getSplitTyp() == SplitbuchungTyp.SPLIT))
            {
              if (hauptBuchung.getZweck() != null
                  && hauptBuchung.getZweck().equals(b.getZweck()))
              {
                zweckVonHauptbuchung = true;
              }
              zweckeVonHauptbuchung.put(b, zweckVonHauptbuchung);
              if (hauptBuchung.getKommentar() != null
                  && hauptBuchung.getKommentar().equals(b.getKommentar()))
              {
                kommentarVonHauptbuchung = true;
              }
              kommentareVonHauptbuchung.put(b, kommentarVonHauptbuchung);
            }
          }

          // Diese Splittung auf alle andern Buchungen übertragen
          Buchung split = null;
          for (Buchung master : hauptBuchungen)
          {
            master.setSplitTyp(SplitbuchungTyp.HAUPT);
            master.setSplitId(Long.valueOf(master.getID()));

            // Belege von der Hauptbuchung entfernen
            belege = master.getBelegList();
            while (belege.hasNext())
            {
              master.removeBeleg(belege.next());
            }

            master.store();

            createGegenbuchung(master).store();

            for (Buchung b : getBuchungen())
            {
              if (!b.isToDelete() && (b.getSplitTyp() == SplitbuchungTyp.SPLIT))
              {
                split = createSplitBuchung(master, b, zweckeVonHauptbuchung,
                    kommentareVonHauptbuchung);
                split.store();

                // Alle Belege der Hauptbuchung der Splitbuchung zuordnen
                belege.begin();
                while (belege.hasNext())
                {
                  split.addBeleg(belege.next());
                }
              }
            }
          }
          hauptBuchungen = null;
          splitbuchungen.clear();
        }
      });
    }
    catch (RemoteException | ApplicationException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      Logger.error("Fehler beim Speichern der Splitbuchung", e);
      throw new ApplicationException(
          "Fehler beim Speichern der Splitbuchung: " + e.getMessage());
    }
  }

  /**
   * Erstellt eine neue Splitbuchung zur Hauptbuchung und fügt sie der
   * Splibuchung hinzu
   * 
   * @return die neue erstellt (Split-) Buchung
   * @throws RemoteException
   * @throws ApplicationException
   */
  public Buchung createSplitBuchung()
      throws RemoteException, ApplicationException
  {
    return createSplitBuchung(getMaster(), getMaster(), null, null);
  }

  /**
   * Erstellt eine Gegenbuchung zur Hauptbuchung
   * 
   * @return die neue erstellt Gegen-Buchung
   * @throws RemoteException
   * @throws ApplicationException
   */
  private Buchung createGegenbuchung(Buchung master)
      throws RemoteException, ApplicationException
  {
    Buchung buch = createSplitBuchung(master, master, null, null);
    addBuchung(buch);
    buch.setBetrag(master.getBetrag().negate());
    buch.setSplitTyp(SplitbuchungTyp.GEGEN);
    return buch;
  }

  /**
   * Erstellt eine Splitbuchung
   * 
   * @param master
   *          Die Hauptbuchung
   * @param origin
   *          Nach diesem Vorbild soll die Buchung erstellt werden
   * @param zweckeVonHauptbuchung
   * @param kommentareVonHauptbuchung
   * @return
   * @throws RemoteException
   */
  private Buchung createSplitBuchung(Buchung master, Buchung origin,
      HashMap<Buchung, Boolean> zweckeVonHauptbuchung,
      HashMap<Buchung, Boolean> kommentareVonHauptbuchung)
      throws RemoteException
  {
    Buchung buch = createNewBuchung(null);
    buch.setAuszugsnummer(master.getAuszugsnummer());
    buch.setBetrag(origin.getBetrag());
    buch.setBlattnummer(master.getBlattnummer());
    buch.setBuchungsartId(origin.getBuchungsartId());
    buch.setBuchungsklasseId(origin.getBuchungsklasseId());
    buch.setDatum(master.getDatum());
    if (kommentareVonHauptbuchung != null
        && kommentareVonHauptbuchung.get(origin))
    {
      buch.setKommentar(master.getKommentar());
    }
    else
    {
      buch.setKommentar(origin.getKommentar());
    }
    buch.setKonto(master.getKonto());
    buch.setSollbuchungID(master.getSollbuchungID());
    buch.setName(master.getName());
    buch.setProjekt(master.getProjekt());
    buch.setSplitId(Long.valueOf(master.getID()));
    buch.setUmsatzid(master.getUmsatzid());
    if (zweckeVonHauptbuchung != null && zweckeVonHauptbuchung.get(origin))
    {
      buch.setZweck(master.getZweck());
    }
    else
    {
      buch.setZweck(origin.getZweck());
    }
    buch.setSteuer(origin.getSteuer());
    buch.setIban(master.getIban());
    buch.setSplitTyp(SplitbuchungTyp.SPLIT);
    buch.setAbrechnungslauf(master.getAbrechnungslauf());
    buch.setArt(master.getArt());

    // Folgende Spalten werden nicht übertragen (Stand 4.1.4):
    // sollbuchung
    // spendenbescheinigung
    // verzicht
    // abschluss
    // geprueft
    // unterlagenwertermittlung
    // herkunftspende
    // bezeichnungsachzuwendung

    buch.setSplitbuchung(this);
    return buch;
  }

  public int getAnzahl()
  {
    return anzahl;
  }

  /**
   * Entfernt eine Buchung aus der Splitbuchung
   * 
   * @param buchung
   */
  public void remove(Buchung buchung)
  {
    splitbuchungen.remove(buchung);
  }

}
