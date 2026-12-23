#ifndef UPDORA_H
#define UPDORA_H

#ifdef __cplusplus
extern "C" {
#endif

/** Compares two SemVer strings (-1 if a < b, 0 if equal, 1 if a > b). */
int updora_compare_semver(const char* a, const char* b);

/** Returns 1 if candidate is strictly newer than current, 0 otherwise. */
int updora_is_newer(const char* candidate, const char* current);

/** Classifies a changelog section heading (0=features,1=fixes,2=security,3=breaking,4=performance,5=improvements,6=other). */
int updora_classify_section(const char* category);

#ifdef __cplusplus
}
#endif

#endif
