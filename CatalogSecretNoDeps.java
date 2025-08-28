// CatalogSecretNoDeps.java
import java.io.*;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

public class CatalogSecretNoDeps {

    // Small BigInteger rational type (reduced)
    static class Fraction {
        BigInteger num, den;
        Fraction(BigInteger n, BigInteger d) {
            if (d.signum() == 0) throw new ArithmeticException("zero denominator");
            if (d.signum() < 0) { n = n.negate(); d = d.negate(); }
            BigInteger g = n.gcd(d);
            if (!g.equals(BigInteger.ONE)) { n = n.divide(g); d = d.divide(g); }
            this.num = n; this.den = d;
        }
        Fraction(long n) { this(BigInteger.valueOf(n), BigInteger.ONE); }
        Fraction(BigInteger n) { this(n, BigInteger.ONE); }
        Fraction add(Fraction o) {
            BigInteger n = this.num.multiply(o.den).add(o.num.multiply(this.den));
            BigInteger d = this.den.multiply(o.den);
            return new Fraction(n, d);
        }
        Fraction multiply(Fraction o) {
            return new Fraction(this.num.multiply(o.num), this.den.multiply(o.den));
        }
        boolean isInteger() { return den.equals(BigInteger.ONE); }
        BigInteger toBigIntExact() {
            if (!isInteger()) throw new ArithmeticException("not integer");
            return num;
        }
        public String toString() {
            return isInteger() ? num.toString() : (num.toString() + "/" + den.toString());
        }
    }

    static String readFile(String path) throws IOException {
        byte[] all = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path));
        return new String(all, StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        String filename = args.length > 0 ? args[0] : "input.json";
        String content = readFile(filename);

        // Extract k from "keys": { ... "k": <num> ... }
        Pattern pKeys = Pattern.compile("\"keys\"\\s*:\\s*\\{(.*?)\\}", Pattern.DOTALL);
        Matcher mk = pKeys.matcher(content);
        int k = -1;
        if (mk.find()) {
            String inside = mk.group(1);
            Pattern pk = Pattern.compile("\"k\"\\s*:\\s*(\\d+)");
            Matcher mkk = pk.matcher(inside);
            if (mkk.find()) k = Integer.parseInt(mkk.group(1));
        }
        if (k == -1) {
            System.err.println("Could not find keys.k in JSON.");
            System.exit(1);
        }

        // Extract numeric entries: "2": { ... "base": "2", ... "value": "111" ... }
        Pattern pEntry = Pattern.compile("\"(\\d+)\"\\s*:\\s*\\{(.*?)\\}", Pattern.DOTALL);
        Matcher m = pEntry.matcher(content);
        TreeMap<Integer, String[]> map = new TreeMap<>();
        Pattern pBase = Pattern.compile("\"base\"\\s*:\\s*\"(\\d+)\"");
        Pattern pValue = Pattern.compile("\"value\"\\s*:\\s*\"([^\"]+)\"");
        while (m.find()) {
            String keyStr = m.group(1);
            String body = m.group(2);
            int key = Integer.parseInt(keyStr);
            Matcher mb = pBase.matcher(body);
            Matcher mv = pValue.matcher(body);
            if (mb.find() && mv.find()) {
                String baseStr = mb.group(1);
                String valStr = mv.group(1);
                map.put(key, new String[] { baseStr, valStr });
            }
        }

        if (map.size() < k) {
            System.err.println("Not enough numeric root entries found: have " + map.size() + ", need " + k);
            System.exit(2);
        }

        // Take first k entries in ascending key order
        List<BigInteger> xs = new ArrayList<>();
        List<BigInteger> ys = new ArrayList<>();
        int cnt = 0;
        for (Map.Entry<Integer, String[]> e : map.entrySet()) {
            if (cnt >= k) break;
            xs.add(BigInteger.valueOf(e.getKey()));
            int base = Integer.parseInt(e.getValue()[0]);
            String val = e.getValue()[1];
            // BigInteger with radix
            BigInteger y = new BigInteger(val, base);
            ys.add(y);
            cnt++;
        }

        // Lagrange interpolation to compute P(0) = sum_i y_i * prod_{j != i} (0 - x_j)/(x_i - x_j)
        Fraction result = new Fraction(BigInteger.ZERO, BigInteger.ONE);
        int msize = xs.size();
        for (int i = 0; i < msize; ++i) {
            Fraction term = new Fraction(ys.get(i));
            BigInteger xi = xs.get(i);
            for (int j = 0; j < msize; ++j) {
                if (i == j) continue;
                BigInteger xj = xs.get(j);
                // multiply by (-xj)/(xi - xj)
                term = term.multiply(new Fraction(xj.negate(), xi.subtract(xj)));
            }
            result = result.add(term);
        }

        System.out.println("Computed secret C (P(0)):");
        if (result.isInteger()) {
            System.out.println(result.toBigIntExact().toString());
        } else {
            System.out.println(result.toString());
        }
    }
}
