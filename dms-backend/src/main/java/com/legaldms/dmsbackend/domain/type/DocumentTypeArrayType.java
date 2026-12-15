package com.legaldms.dmsbackend.domain.type;

import com.legaldms.dmsbackend.domain.DocumentType;
import java.io.Serializable;
import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Arrays;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.usertype.UserType;

/**
 * Maps the PostgreSQL named enum array {@code document_type[]} to
 * {@code DocumentType[]}. The JDBC array is created with the named enum type so
 * PostgreSQL accepts it without an explicit cast.
 */
public class DocumentTypeArrayType implements UserType<DocumentType[]> {

    private static final String PG_TYPE = "document_type";

    @Override
    public int getSqlType() {
        return Types.ARRAY;
    }

    @Override
    public Class<DocumentType[]> returnedClass() {
        return DocumentType[].class;
    }

    @Override
    public boolean equals(DocumentType[] x, DocumentType[] y) {
        return Arrays.equals(x, y);
    }

    @Override
    public int hashCode(DocumentType[] x) {
        return Arrays.hashCode(x);
    }

    @Override
    public DocumentType[] nullSafeGet(ResultSet rs, int position, SharedSessionContractImplementor session, Object owner)
            throws SQLException {
        Array array = rs.getArray(position);
        if (array == null) {
            return null;
        }
        try {
            Object[] raw = (Object[]) array.getArray();
            DocumentType[] result = new DocumentType[raw.length];
            for (int i = 0; i < raw.length; i++) {
                result[i] = raw[i] == null ? null : DocumentType.valueOf(raw[i].toString());
            }
            return result;
        } finally {
            array.free();
        }
    }

    @Override
    public void nullSafeSet(PreparedStatement st, DocumentType[] value, int index, SharedSessionContractImplementor session)
            throws SQLException {
        if (value == null) {
            st.setNull(index, Types.ARRAY);
        } else {
            String[] names = new String[value.length];
            for (int i = 0; i < value.length; i++) {
                names[i] = value[i] == null ? null : value[i].name();
            }
            Array array = st.getConnection().createArrayOf(PG_TYPE, names);
            st.setArray(index, array);
        }
    }

    @Override
    public DocumentType[] deepCopy(DocumentType[] value) {
        return value == null ? null : value.clone();
    }

    @Override
    public boolean isMutable() {
        return false;
    }

    @Override
    public Serializable disassemble(DocumentType[] value) {
        return deepCopy(value);
    }

    @Override
    public DocumentType[] assemble(Serializable cached, Object owner) {
        return cached == null ? null : ((DocumentType[]) cached).clone();
    }
}
