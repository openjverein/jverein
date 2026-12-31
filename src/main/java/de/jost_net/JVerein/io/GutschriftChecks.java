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
package de.jost_net.JVerein.io;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Rechnung;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.jost_net.JVerein.server.Bug;
import de.jost_net.JVerein.server.IGutschriftProvider;
import de.jost_net.OBanToo.SEPA.BIC;
import de.jost_net.OBanToo.SEPA.IBAN;
import de.jost_net.OBanToo.SEPA.SEPAException;

public class GutschriftChecks
{
  public static String doChecks(AbrechnungSEPAParam params,
      IGutschriftProvider provider, ArrayList<Bug> bugs) throws RemoteException
  {
    String meldung;

    if (!(provider instanceof Lastschrift)
        && provider.getGutschriftZahler() == null)
    {
      meldung = "Kein Zahler konfiguriert!";
      if (bugs != null)
      {
        bugs.add(new Bug(provider, meldung, Bug.WARNING));
      }
      else
      {
        return meldung;
      }
    }

    if (provider instanceof Lastschrift
        && provider.getGutschriftZahler() == null)
    {
      meldung = "Es ist kein Mitglied konfiguriert!";
      if (bugs != null)
      {
        bugs.add(new Bug(provider, meldung, Bug.WARNING));
      }
      else
      {
        return meldung;
      }
    }

    // Bei Lastschrift ohne Zahler erstatten wir auf das gleiche Konto
    // wie bei der Lastschrift
    if (provider.getGutschriftZahler() != null)
    {
      String iban = provider.getGutschriftZahler().getIban();
      if (iban == null || iban.isEmpty())
      {
        meldung = "Bei dem Mitglied ist keine IBAN gesetzt!";
        if (bugs != null)
        {
          bugs.add(
              new Bug(provider.getGutschriftZahler(), meldung, Bug.WARNING));
        }
        else
        {
          return meldung;
        }
      }
      else
      {
        try
        {
          new IBAN(iban);
        }
        catch (SEPAException e)
        {
          meldung = "Ungültige IBAN des Mitglieds!";
          if (bugs != null)
          {
            bugs.add(
                new Bug(provider.getGutschriftZahler(), meldung, Bug.WARNING));
          }
          else
          {
            return meldung;
          }
        }
      }
      String bic = provider.getGutschriftZahler().getBic();
      if (bic == null || bic.isEmpty())
      {
        meldung = "Bei dem Mitglied ist keine BIC gesetzt.";
        if (bugs != null)
        {
          bugs.add(new Bug(provider.getGutschriftZahler(), meldung, Bug.HINT));
        }
      }
      else
      {
        try
        {
          new BIC(bic);
        }
        catch (SEPAException e)
        {
          meldung = "Ungültige BIC des Mitglieds!";
          if (bugs != null)
          {
            bugs.add(
                new Bug(provider.getGutschriftZahler(), meldung, Bug.WARNING));
          }
          else
          {
            return meldung;
          }
        }
      }
    }

    // Keine Gutschrift bei Erstattungen
    if (provider.getBetrag().signum() < 0)
    {
      meldung = "Der Betrag ist negativ!";
      if (bugs != null)
      {
        bugs.add(new Bug(provider, meldung, Bug.WARNING));
      }
      else
      {
        return meldung;
      }
    }

    // Keine Gutschrift bei negativer Einzahlung
    if (provider.getIstSumme().signum() < 0)
    {
      meldung = "Der Zahlungseingang ist negativ, dadurch kann nichts erstattet werden!";
      if (bugs != null)
      {
        bugs.add(new Bug(provider, meldung, Bug.WARNING));
      }
      else
      {
        return meldung;
      }
    }

    if (provider instanceof Sollbuchung)
    {
      meldung = checkSollbuchung(params, (Sollbuchung) provider, bugs);
      if (meldung != null)
      {
        return meldung;
      }
    }

    List<Sollbuchung> sollbList = null;
    if (provider instanceof Rechnung)
    {
      sollbList = ((Rechnung) provider).getSollbuchungList();
      if (sollbList == null || sollbList.isEmpty())
      {
        meldung = "Die Rechnung hat keine Sollbuchungen!";
        if (bugs != null)
        {
          bugs.add(new Bug(provider, meldung, Bug.WARNING));
        }
        else
        {
          return meldung;
        }
      }
      if (sollbList != null)
      {
        for (Sollbuchung sollb : sollbList)
        {
          meldung = checkSollbuchung(params, (Sollbuchung) sollb, bugs);
          if (meldung != null)
          {
            return meldung;
          }
        }
      }
    }

    boolean fixbetragabrechnen = params.fixerBetragAbrechnen;
    BigDecimal fixerbetrag = params.betrag;
    if (provider instanceof Rechnung && fixbetragabrechnen && sollbList != null
        && sollbList.size() > 1
        && (provider.getBetrag().compareTo(provider.getIstSumme()) > 0))
    {
      // Bei Gesamtrechnung erlauben wir nicht, dass eine beteiligte Sollbuchung
      // überzahlt ist falls es Ausgleichsbuchungen gibt, also nicht die ganze
      // Rechnung überzahlt ist. Das ist im Code nicht implementiert.
      for (Sollbuchung sollbuchung : sollbList)
      {
        if (sollbuchung.getIstSumme().compareTo(sollbuchung.getBetrag()) > 0)
        {
          meldung = "Die Gesamtrechnung enthält eine überzahlte Sollbuchung!";
          if (bugs != null)
          {
            bugs.add(new Bug(sollbuchung, meldung, Bug.WARNING));
          }
          else
          {
            return meldung;
          }
        }
      }
    }

    if (fixbetragabrechnen)
    {
      // Beträge bestimmen
      BigDecimal tmp = provider.getBetrag().subtract(provider.getIstSumme());
      BigDecimal offenbetrag = tmp.signum() > 0 ? tmp : BigDecimal.ZERO;
      tmp = fixerbetrag.subtract(offenbetrag);
      BigDecimal ueberweisungsbetrag = tmp.signum() > 0 ? tmp : BigDecimal.ZERO;
      tmp = fixerbetrag.subtract(ueberweisungsbetrag);
      BigDecimal ausgleichsbetrag = tmp.signum() > 0 ? tmp : BigDecimal.ZERO;

      Sollbuchung sollbFix = null;
      if (provider instanceof Rechnung)
      {
        // Fixer Betrag bei Gesamtrechnung wird nicht unterstützt
        // Bei welcher Sollbuchung soll man da die Erstattung ausgleichen?
        if (sollbList != null && sollbList.size() > 1)
        {
          meldung = "Fixer Betrag bei Gesamtrechnungen wird nicht unterstützt!";
          if (bugs != null)
          {
            bugs.add(new Bug(provider, meldung, Bug.WARNING));
          }
          else
          {
            return meldung;
          }
        }

        if (sollbList != null && sollbList.size() == 1)
        {
          sollbFix = ((Rechnung) provider).getSollbuchungList().get(0);
        }
      }

      if (provider instanceof Sollbuchung)
      {
        sollbFix = (Sollbuchung) provider;
      }

      if (sollbFix != null
          && !checkVorhandenePosten(params, sollbFix, ausgleichsbetrag))
      {
        meldung = "Der Betrag der Sollbuchungspositionen mit der gewählten Buchungsart, \n"
            + "Buchungsklasse und Steuer ist nicht ausreichend!";
        if (bugs != null)
        {
          bugs.add(new Bug(provider, meldung, Bug.WARNING));
        }
        else
        {
          return meldung;
        }
      }

      if (ausgleichsbetrag.signum() > 0)
      {
        meldung = "Der Erstattungsbetrag wird mit offenen Forderungen verrechnet!";
        if (bugs != null)
        {
          bugs.add(new Bug(provider, meldung, Bug.HINT));
        }
      }
    }
    return null;
  }

  private static String checkSollbuchung(AbrechnungSEPAParam params,
      Sollbuchung sollb, ArrayList<Bug> bugs) throws RemoteException
  {
    String meldung;
    List<SollbuchungPosition> posList = sollb.getSollbuchungPositionList();
    if (posList == null || posList.isEmpty())
    {
      meldung = "Die Sollbuchung hat keine Sollbuchungspositionen!";
      if (bugs != null)
      {
        bugs.add(new Bug(sollb, meldung, Bug.WARNING));
      }
      else
      {
        return meldung;
      }
    }
    else
    {
      for (SollbuchungPosition pos : posList)
      {
        if (pos.getBuchungsart() == null)
        {
          meldung = "Es haben nicht alle Sollbuchungspositionen eine Buchungsart!";
          if (bugs != null)
          {
            bugs.add(new Bug(sollb, meldung, Bug.WARNING));
          }
          else
          {
            return meldung;
          }
          break;
        }
      }
    }
    List<Buchung> buList = sollb.getBuchungList();
    if (buList != null && !buList.isEmpty())
    {
      for (Buchung bu : buList)
      {
        if (bu.getBuchungsart() == null)
        {
          meldung = "Die zugeordnete Buchung hat keine Buchungsart!";
          if (bugs != null)
          {
            bugs.add(new Bug(bu, meldung, Bug.WARNING));
          }
          else
          {
            return meldung;
          }
        }
      }
    }
    return null;
  }

  private static boolean checkVorhandenePosten(AbrechnungSEPAParam params,
      Sollbuchung sollb, BigDecimal ausgleichsbetrag) throws RemoteException
  {
    boolean buchungsklasseInBuchung = (Boolean) Einstellungen
        .getEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG);
    boolean steuerInBuchung = (Boolean) Einstellungen
        .getEinstellung(Property.STEUERINBUCHUNG);

    BigDecimal summe = BigDecimal.ZERO;
    for (SollbuchungPosition pos : sollb.getSollbuchungPositionList())
    {
      if (pos.getBuchungsart() == null
          || (buchungsklasseInBuchung && pos.getBuchungsklasse() == null))
      {
        continue;
      }
      String posSteuer = pos.getSteuer() != null ? pos.getSteuer().getID()
          : "0";
      String posKlasse = pos.getBuchungsklasse() != null
          ? pos.getBuchungsklasse().getID()
          : "0";
      String paramsSteuer = params.steuer != null ? params.steuer.getID() : "0";
      String paramKlasse = params.buchungsklasse != null
          ? params.buchungsklasse.getID()
          : "0";
      if (!pos.getBuchungsart().getID().equals(params.buchungsart.getID())
          || (buchungsklasseInBuchung && !posKlasse.equals(paramKlasse))
          || (steuerInBuchung && !posSteuer.equals(paramsSteuer)))
      {
        continue;
      }
      summe = summe.add(pos.getBetrag());
    }
    if (summe.compareTo(params.betrag) < 0)
    {
      // Es gibt nicht genügend Betrag für die Erstattung
      return false;
    }
    return true;
  }
}
