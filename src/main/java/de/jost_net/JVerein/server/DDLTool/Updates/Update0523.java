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
import de.jost_net.JVerein.server.DDLTool.Column;
import de.jost_net.JVerein.server.DDLTool.Index;
import de.jost_net.JVerein.server.DDLTool.Table;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class Update0523 extends AbstractDDLUpdate
{
  public Update0523(String driver, ProgressMonitor monitor, Connection conn)
  {
    super(driver, monitor, conn);
  }

  @Override
  public void run() throws ApplicationException
  {
    // Alte Kursteilnehmer löschen
    execute(dropTable("kursteilnehmer"));

    // Der neue Kurs
    Table kt = new Table("kurs");
    Column kpk = new Column("id", COLTYPE.BIGINT, 19, null, true, true);
    kt.add(kpk);
    kt.setPrimaryKey(kpk);
    kt.add(new Column("von", COLTYPE.DATE, 1, null, true, false));
    kt.add(new Column("bis", COLTYPE.DATE, 1, null, true, false));
    kt.add(new Column("veranstalter", COLTYPE.VARCHAR, 50, null, false, false));
    kt.add(new Column("bezeichnung", COLTYPE.VARCHAR, 30, null, false, false));
    kt.add(new Column("betrag", COLTYPE.DECIMAL, 15, null, false, false));
    execute(this.createTable(kt));

    // Der neue Kursteilnehmer
    Table tlnt = new Table("kursteilnehmer");
    Column pk = new Column("id", COLTYPE.BIGINT, 19, null, true, true);
    tlnt.add(pk);
    tlnt.setPrimaryKey(pk);
    Column mitglied = new Column("mitglied", COLTYPE.BIGINT, 4, null, true,
        false);
    tlnt.add(mitglied);
    Column kurs = new Column("kurs", COLTYPE.BIGINT, 4, null, true, false);
    tlnt.add(kurs);
    tlnt.add(new Column("ergebnis", COLTYPE.VARCHAR, 50, null, false, false));
    execute(this.createTable(tlnt));

    Index idx1 = new Index("ixKursteilnehmerMitglied", false);
    idx1.add(mitglied);
    execute(idx1.getCreateIndex("kursteilnehmer"));
    execute(createForeignKey("fkKursteilnehmerMitglied", "kursteilnehmer",
        "mitglied", "mitglied", "id", "CASCADE", "NO ACTION"));

    Index idx2 = new Index("ixKursteilnehmerKurs", false);
    idx2.add(kurs);
    execute(idx2.getCreateIndex("kursteilnehmer"));
    execute(createForeignKey("fkKursteilnehmerKurs", "kursteilnehmer", "kurs",
        "kurs", "id", "CASCADE", "NO ACTION"));

  }
}
