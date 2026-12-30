package io.github.commanea.cmdbserver.common.mybatis;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;

/** 참/거짓을 {@code Y}, {@code N}으로 저장한다. Oracle 19c에는 BOOLEAN이 없다. */
@MappedTypes({Boolean.class, boolean.class})
public class YesNoTypeHandler extends BaseTypeHandler<Boolean> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, Boolean value, JdbcType type) throws SQLException {
        ps.setString(i, value ? "Y" : "N");
    }

    @Override
    public Boolean getNullableResult(ResultSet rs, String column) throws SQLException {
        return toBoolean(rs.getString(column));
    }

    @Override
    public Boolean getNullableResult(ResultSet rs, int column) throws SQLException {
        return toBoolean(rs.getString(column));
    }

    @Override
    public Boolean getNullableResult(CallableStatement cs, int column) throws SQLException {
        return toBoolean(cs.getString(column));
    }

    private static Boolean toBoolean(String value) {
        return value == null ? null : "Y".equals(value);
    }
}
