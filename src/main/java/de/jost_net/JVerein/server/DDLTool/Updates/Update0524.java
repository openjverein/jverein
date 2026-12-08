/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without 
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See 
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 **********************************************************************/
package de.jost_net.JVerein.server.DDLTool.Updates;

import java.sql.Connection;

import de.jost_net.JVerein.server.DDLTool.AbstractDDLUpdate;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class Update0524 extends AbstractDDLUpdate
{
  public Update0524(String driver, ProgressMonitor monitor, Connection conn)
  {
    super(driver, monitor, conn);
  }

  @Override
  public void run() throws ApplicationException
  {
    // Ein fehlendes Datum wurde bisher im Programm durch den 1.1.1900 ersetzt
    // (Einstellungen.NODATE). Als Mandatsdatum ist dieser Platzhalter auch in
    // die Datenbank gelangt, z.B. beim Umwandeln des Kontoinhabers in ein
    // Nicht-Mitglied. Beim Mitglied bedeutet er "kein Mandatsdatum" und wird
    // zu NULL.
    //
    // Die Tabelle lastschrift bleibt unverändert. Steht dort der 1.1.1900,
    // ging er so als Datum der Unterschrift in den Auftrag an die Bank; die
    // Zeile gibt wieder, was erzeugt wurde.
    execute(
        "UPDATE mitglied SET mandatdatum = NULL WHERE mandatdatum = '1900-01-01'");
  }
}
