# Regler för R8 (krympning och optimering av release-bygget).

# Behåll de riktiga klass- och metodnamnen. Det kostar lite storlek men gör att Baseline Profile
# (förkompileringen av startkoden) får stabila namn, och att kraschrapporter går att läsa.
-dontobfuscate
