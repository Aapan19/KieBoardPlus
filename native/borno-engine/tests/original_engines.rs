//! Avro and the original "বর্ণ ফোনেটিক" must behave exactly like the upstream (JayedAhsan/Kiebord) engines,
//! whatever is changed for Borno+. The golden file holds the outputs of the untouched upstream engine.
use borno_engine::translit::borno_phonetic_original::BornoPhonetic;
use borno_engine::translit::get_phonetic_transliterator;

#[test]
fn avro_and_borno_phonetic_match_upstream() {
    let golden = include_str!("golden_original_engines.tsv");
    let borno = get_phonetic_transliterator("bn_borno_phonetic").expect("bn_borno_phonetic engine");
    let avro = get_phonetic_transliterator("bn_avro").expect("bn_avro engine");
    let mut bad = Vec::new();
    let mut rows = 0;
    for line in golden.lines() {
        let c: Vec<&str> = line.split('\t').collect();
        if c.len() < 5 { continue; }
        rows += 1;
        let w = c[0];
        if borno.transliterate(w) != c[1] { bad.push(format!("borno {w}")); }
        if avro.transliterate(w) != c[2] { bad.push(format!("avro {w}")); }
        if BornoPhonetic::suggest_transliterations(w).join("|") != c[3] { bad.push(format!("borno-suggest {w}")); }
        if BornoPhonetic::suggest_transliterations_avro(w).join("|") != c[4] { bad.push(format!("avro-suggest {w}")); }
    }
    assert!(rows > 500, "golden file too small: {rows}");
    assert!(bad.is_empty(), "{} differences from upstream, e.g. {:?}", bad.len(), &bad[..bad.len().min(10)]);
}

#[test]
fn avro_kontaktype_words_are_upstream() {
    let avro = get_phonetic_transliterator("bn_avro").unwrap();
    assert_eq!(avro.transliterate("kOnoTa"), "কোনটা");
    assert_eq!(avro.transliterate("KOnoTa"), "কোনটা");
}
