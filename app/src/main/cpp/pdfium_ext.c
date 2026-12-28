#include <jni.h>
#include <dlfcn.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

typedef void *FPDF_DOCUMENT;
typedef void *FPDF_PAGE;
typedef void *FPDF_STRUCTTREE;
typedef void *FPDF_STRUCTELEMENT;
typedef void *FPDF_PAGEOBJECT;
typedef void *FPDF_PAGEOBJECTMARK;
typedef void *FPDF_BITMAP;

typedef struct Holder {
    unsigned char *bytes;
    FPDF_DOCUMENT document;
    struct Holder *next;
} Holder;

static Holder *holders = NULL;

static struct {
    void (*init_library)(void);
    int (*page_count)(FPDF_DOCUMENT);
    FPDF_DOCUMENT (*load_memory)(const void *, int, const char *);
    void (*close_doc)(FPDF_DOCUMENT);
    FPDF_PAGE (*load_page)(FPDF_DOCUMENT, int);
    void (*close_page)(FPDF_PAGE);
    float (*page_width)(FPDF_PAGE);
    float (*page_height)(FPDF_PAGE);
    FPDF_STRUCTTREE (*struct_get)(FPDF_PAGE);
    void (*struct_close)(FPDF_STRUCTTREE);
    int (*struct_count)(FPDF_STRUCTTREE);
    FPDF_STRUCTELEMENT (*struct_child)(FPDF_STRUCTTREE, int);
    int (*elem_count)(FPDF_STRUCTELEMENT);
    FPDF_STRUCTELEMENT (*elem_child)(FPDF_STRUCTELEMENT, int);
    int (*elem_child_mcid)(FPDF_STRUCTELEMENT, int);
    int (*elem_mcid_count)(FPDF_STRUCTELEMENT);
    int (*elem_mcid_at)(FPDF_STRUCTELEMENT, int);
    unsigned long (*elem_type)(FPDF_STRUCTELEMENT, void *, unsigned long);
    unsigned long (*elem_alt)(FPDF_STRUCTELEMENT, void *, unsigned long);
    int (*obj_count)(FPDF_PAGE);
    FPDF_PAGEOBJECT (*obj_at)(FPDF_PAGE, int);
    int (*form_count)(FPDF_PAGEOBJECT);
    FPDF_PAGEOBJECT (*form_at)(FPDF_PAGEOBJECT, int);
    int (*obj_type)(FPDF_PAGEOBJECT);
    int (*obj_bounds)(FPDF_PAGEOBJECT, float *, float *, float *, float *);
    int (*mark_count)(FPDF_PAGEOBJECT);
    FPDF_PAGEOBJECTMARK (*mark_at)(FPDF_PAGEOBJECT, unsigned long);
    int (*mark_int)(FPDF_PAGEOBJECTMARK, const char *, int *);
    int (*mark_name)(FPDF_PAGEOBJECTMARK, unsigned short *, unsigned long, unsigned long *);
    FPDF_BITMAP (*image_bitmap)(FPDF_PAGEOBJECT);
    void (*bitmap_destroy)(FPDF_BITMAP);
    int (*bitmap_format)(FPDF_BITMAP);
    int (*bitmap_width)(FPDF_BITMAP);
    int (*bitmap_height)(FPDF_BITMAP);
    int (*bitmap_stride)(FPDF_BITMAP);
    void *(*bitmap_buffer)(FPDF_BITMAP);
    int ready;
} api;

static void *symbol(void *library, const char *name) {
    return dlsym(library, name);
}

static void *already_loaded_pdfium(void) {
    FILE *maps;
    char line[768];
    void *handle = NULL;
    maps = fopen("/proc/self/maps", "r");
    if (maps == NULL) return NULL;
    while (fgets(line, sizeof(line), maps) != NULL) {
        char *path = strchr(line, '/');
        char *newline;
        if (path == NULL || strstr(path, "libpdfium.so") == NULL) continue;
        if (strstr(path, "libpdfiumandroid.so") != NULL) continue;
        newline = strchr(path, '\n');
        if (newline != NULL) *newline = '\0';
        handle = dlopen(path, RTLD_NOW | RTLD_NOLOAD);
        if (handle != NULL) break;
    }
    fclose(maps);
    return handle;
}

static void bind_api(void) {
    void *library;
    if (api.ready) return;
    library = already_loaded_pdfium();
    if (library == NULL) library = dlopen("libpdfium.so", RTLD_NOW | RTLD_NOLOAD);
    if (library == NULL) return;
    api.init_library = symbol(library, "FPDF_InitLibrary");
    if (api.init_library != NULL) api.init_library();
    api.page_count = symbol(library, "FPDF_GetPageCount");
    api.load_memory = symbol(library, "FPDF_LoadMemDocument");
    api.close_doc = symbol(library, "FPDF_CloseDocument");
    api.load_page = symbol(library, "FPDF_LoadPage");
    api.close_page = symbol(library, "FPDF_ClosePage");
    api.page_width = symbol(library, "FPDF_GetPageWidthF");
    api.page_height = symbol(library, "FPDF_GetPageHeightF");
    api.struct_get = symbol(library, "FPDF_StructTree_GetForPage");
    api.struct_close = symbol(library, "FPDF_StructTree_Close");
    api.struct_count = symbol(library, "FPDF_StructTree_CountChildren");
    api.struct_child = symbol(library, "FPDF_StructTree_GetChildAtIndex");
    api.elem_count = symbol(library, "FPDF_StructElement_CountChildren");
    api.elem_child = symbol(library, "FPDF_StructElement_GetChildAtIndex");
    api.elem_child_mcid = symbol(library, "FPDF_StructElement_GetChildMarkedContentID");
    api.elem_mcid_count = symbol(library, "FPDF_StructElement_GetMarkedContentIdCount");
    api.elem_mcid_at = symbol(library, "FPDF_StructElement_GetMarkedContentIdAtIndex");
    api.elem_type = symbol(library, "FPDF_StructElement_GetType");
    api.elem_alt = symbol(library, "FPDF_StructElement_GetAltText");
    api.obj_count = symbol(library, "FPDFPage_CountObjects");
    api.obj_at = symbol(library, "FPDFPage_GetObject");
    api.form_count = symbol(library, "FPDFFormObj_CountObjects");
    api.form_at = symbol(library, "FPDFFormObj_GetObject");
    api.obj_type = symbol(library, "FPDFPageObj_GetType");
    api.obj_bounds = symbol(library, "FPDFPageObj_GetBounds");
    api.mark_count = symbol(library, "FPDFPageObj_CountMarks");
    api.mark_at = symbol(library, "FPDFPageObj_GetMark");
    api.mark_int = symbol(library, "FPDFPageObjMark_GetParamIntValue");
    api.mark_name = symbol(library, "FPDFPageObjMark_GetName");
    api.image_bitmap = symbol(library, "FPDFImageObj_GetBitmap");
    api.bitmap_destroy = symbol(library, "FPDFBitmap_Destroy");
    api.bitmap_format = symbol(library, "FPDFBitmap_GetFormat");
    api.bitmap_width = symbol(library, "FPDFBitmap_GetWidth");
    api.bitmap_height = symbol(library, "FPDFBitmap_GetHeight");
    api.bitmap_stride = symbol(library, "FPDFBitmap_GetStride");
    api.bitmap_buffer = symbol(library, "FPDFBitmap_GetBuffer");
    api.ready = api.load_memory != NULL && api.struct_get != NULL && api.obj_at != NULL;
}

static jstring utf16_string(JNIEnv *env, unsigned long (*read)(FPDF_STRUCTELEMENT, void *, unsigned long), FPDF_STRUCTELEMENT element) {
    unsigned long size;
    jchar *chars;
    unsigned long index;
    unsigned long count;
    jstring text;
    char *buffer;
    if (read == NULL) return NULL;
    size = read(element, NULL, 0);
    if (size < 4) return NULL;
    buffer = malloc(size);
    if (buffer == NULL) return NULL;
    read(element, buffer, size);
    count = (size / 2) - 1;
    chars = malloc(count * sizeof(jchar));
    if (chars == NULL) {
        free(buffer);
        return NULL;
    }
    for (index = 0; index < count; index++) {
        chars[index] = (unsigned char) buffer[index * 2] | ((unsigned char) buffer[index * 2 + 1] << 8);
    }
    text = (*env)->NewString(env, chars, (jsize) count);
    free(chars);
    free(buffer);
    return text;
}

static void append_mcid(char *buffer, size_t capacity, int mcid) {
    char piece[16];
    if (mcid < 0) return;
    if (buffer[0] != '\0') strncat(buffer, ",", capacity - strlen(buffer) - 1);
    snprintf(piece, sizeof(piece), "%d", mcid);
    strncat(buffer, piece, capacity - strlen(buffer) - 1);
}

static void walk_element(JNIEnv *env, jobject list, jmethodID add, FPDF_STRUCTELEMENT element, int parent, int *next_id, int depth) {
    int id;
    int child;
    int children;
    int marks;
    int mark;
    char mcids[512];
    jstring type;
    jstring alt;
    const char *type_chars;
    const char *alt_chars;
    char record[1024];
    jstring line;
    if (element == NULL || depth > 32 || *next_id > 4000) return;
    id = (*next_id)++;
    mcids[0] = '\0';
    children = api.elem_count != NULL ? api.elem_count(element) : 0;
    for (child = 0; child < children; child++) {
        int mcid = api.elem_child_mcid != NULL ? api.elem_child_mcid(element, child) : -1;
        if (mcid >= 0) append_mcid(mcids, sizeof(mcids), mcid);
    }
    marks = api.elem_mcid_count != NULL ? api.elem_mcid_count(element) : 0;
    for (mark = 0; mark < marks; mark++) {
        int mcid = api.elem_mcid_at != NULL ? api.elem_mcid_at(element, mark) : -1;
        append_mcid(mcids, sizeof(mcids), mcid);
    }
    type = utf16_string(env, api.elem_type, element);
    alt = utf16_string(env, api.elem_alt, element);
    type_chars = type != NULL ? (*env)->GetStringUTFChars(env, type, NULL) : "";
    alt_chars = alt != NULL ? (*env)->GetStringUTFChars(env, alt, NULL) : "";
    snprintf(record, sizeof(record), "%d\x1f%d\x1f%s\x1f%s\x1f%s", id, parent, type_chars != NULL ? type_chars : "", mcids, alt_chars != NULL ? alt_chars : "");
    line = (*env)->NewStringUTF(env, record);
    (*env)->CallBooleanMethod(env, list, add, line);
    if (type != NULL) (*env)->ReleaseStringUTFChars(env, type, type_chars);
    if (alt != NULL) (*env)->ReleaseStringUTFChars(env, alt, alt_chars);
    for (child = 0; child < children; child++) {
        int mcid = api.elem_child_mcid != NULL ? api.elem_child_mcid(element, child) : -1;
        if (mcid < 0 && api.elem_child != NULL) walk_element(env, list, add, api.elem_child(element, child), id, next_id, depth + 1);
    }
}

static int object_mcid(FPDF_PAGEOBJECT object) {
    int count;
    int index;
    if (api.mark_count == NULL || api.mark_at == NULL || api.mark_int == NULL) return -1;
    count = api.mark_count(object);
    for (index = 0; index < count; index++) {
        int value = -1;
        FPDF_PAGEOBJECTMARK mark = api.mark_at(object, (unsigned long) index);
        if (mark != NULL && api.mark_int(mark, "MCID", &value)) return value;
    }
    return -1;
}

static int object_artifact(FPDF_PAGEOBJECT object) {
    int count;
    int index;
    if (api.mark_count == NULL || api.mark_at == NULL || api.mark_name == NULL) return 0;
    count = api.mark_count(object);
    for (index = 0; index < count; index++) {
        unsigned long needed = 0;
        unsigned short name[16];
        FPDF_PAGEOBJECTMARK mark = api.mark_at(object, (unsigned long) index);
        if (mark == NULL || !api.mark_name(mark, NULL, 0, &needed)) continue;
        if (needed < 18 || needed > sizeof(name)) continue;
        if (!api.mark_name(mark, name, sizeof(name), &needed)) continue;
        if ((name[0] == 'A' || name[0] == 'a') &&
            (name[1] == 'r' || name[1] == 'R') &&
            (name[2] == 't' || name[2] == 'T') &&
            (name[3] == 'i' || name[3] == 'I') &&
            (name[4] == 'f' || name[4] == 'F') &&
            (name[5] == 'a' || name[5] == 'A') &&
            (name[6] == 'c' || name[6] == 'C') &&
            (name[7] == 't' || name[7] == 'T') &&
            name[8] == 0) {
            return 1;
        }
    }
    return 0;
}

JNIEXPORT jlong JNICALL Java_com_yajana_odu_pdf_PdfNative_open(JNIEnv *env, jobject thiz, jstring path) {
    const char *chars;
    FILE *file;
    Holder *holder;
    long length;
    FPDF_DOCUMENT document;
    (void) thiz;
    bind_api();
    if (!api.ready) return 0;
    if (api.init_library != NULL) api.init_library();
    chars = (*env)->GetStringUTFChars(env, path, NULL);
    file = fopen(chars, "rb");
    (*env)->ReleaseStringUTFChars(env, path, chars);
    if (file == NULL) return 0;
    if (fseek(file, 0, SEEK_END) != 0) {
        fclose(file);
        return 0;
    }
    length = ftell(file);
    if (length <= 0 || length > 1024L * 1024L * 64L) {
        fclose(file);
        return 0;
    }
    holder = calloc(1, sizeof(Holder));
    if (holder == NULL) {
        fclose(file);
        return 0;
    }
    holder->bytes = malloc((size_t) length);
    if (holder->bytes == NULL) {
        fclose(file);
        free(holder);
        return 0;
    }
    rewind(file);
    if (fread(holder->bytes, 1, (size_t) length, file) != (size_t) length) {
        fclose(file);
        free(holder->bytes);
        free(holder);
        return 0;
    }
    fclose(file);
    document = api.load_memory(holder->bytes, (int) length, NULL);
    if (document == NULL) {
        free(holder->bytes);
        free(holder);
        return 0;
    }
    holder->document = document;
    holder->next = holders;
    holders = holder;
    return (jlong) (intptr_t) document;
}

JNIEXPORT void JNICALL Java_com_yajana_odu_pdf_PdfNative_close(JNIEnv *env, jobject thiz, jlong document) {
    Holder **link;
    (void) env;
    (void) thiz;
    if (document == 0) return;
    if (api.close_doc != NULL) api.close_doc((FPDF_DOCUMENT) (intptr_t) document);
    for (link = &holders; *link != NULL; link = &(*link)->next) {
        if ((*link)->document == (FPDF_DOCUMENT) (intptr_t) document) {
            Holder *holder = *link;
            *link = holder->next;
            free(holder->bytes);
            free(holder);
            return;
        }
    }
}

JNIEXPORT jint JNICALL Java_com_yajana_odu_pdf_PdfNative_pageCount(JNIEnv *env, jobject thiz, jlong document) {
    (void) env;
    (void) thiz;
    if (document == 0 || api.page_count == NULL) return 0;
    return api.page_count((FPDF_DOCUMENT) (intptr_t) document);
}

JNIEXPORT jobject JNICALL Java_com_yajana_odu_pdf_PdfNative_structureLines(JNIEnv *env, jobject thiz, jlong document, jint page_index) {
    FPDF_PAGE page;
    FPDF_STRUCTTREE tree;
    jclass list_class;
    jmethodID init;
    jmethodID add;
    jobject list;
    int count;
    int index;
    int next_id = 0;
    (void) thiz;
    if (document == 0 || !api.ready) return NULL;
    page = api.load_page((FPDF_DOCUMENT) (intptr_t) document, page_index);
    if (page == NULL) return NULL;
    tree = api.struct_get(page);
    list_class = (*env)->FindClass(env, "java/util/ArrayList");
    init = (*env)->GetMethodID(env, list_class, "<init>", "()V");
    add = (*env)->GetMethodID(env, list_class, "add", "(Ljava/lang/Object;)Z");
    list = (*env)->NewObject(env, list_class, init);
    if (tree != NULL) {
        count = api.struct_count(tree);
        for (index = 0; index < count; index++) {
            walk_element(env, list, add, api.struct_child(tree, index), -1, &next_id, 0);
        }
        api.struct_close(tree);
    }
    api.close_page(page);
    return list;
}

static int emit_object(FPDF_PAGEOBJECT object, int object_index, jfloat **values, int *written, int *capacity) {
    float left = 0, bottom = 0, right = 0, top = 0;
    int type;
    jfloat *grown;
    if (object == NULL) return 1;
    type = api.obj_type(object);
    if (type == 5 && api.form_count != NULL && api.form_at != NULL) {
        int children = api.form_count(object);
        int child;
        for (child = 0; child < children; child++) {
            if (!emit_object(api.form_at(object, child), -1, values, written, capacity)) return 0;
        }
        return 1;
    }
    if (type != 1 && type != 2 && type != 3) return 1;
    if (!api.obj_bounds(object, &left, &bottom, &right, &top)) return 1;
    if (*written >= *capacity) {
        int next = (*capacity == 0) ? 32 : (*capacity * 2);
        grown = realloc(*values, (size_t) next * 8 * sizeof(jfloat));
        if (grown == NULL) return 0;
        *values = grown;
        *capacity = next;
    }
    (*values)[*written * 8] = (jfloat) type;
    (*values)[*written * 8 + 1] = (jfloat) object_mcid(object);
    (*values)[*written * 8 + 2] = left;
    (*values)[*written * 8 + 3] = bottom;
    (*values)[*written * 8 + 4] = right;
    (*values)[*written * 8 + 5] = top;
    (*values)[*written * 8 + 6] = (jfloat) object_index;
    (*values)[*written * 8 + 7] = (jfloat) object_artifact(object);
    (*written)++;
    return 1;
}

JNIEXPORT jfloatArray JNICALL Java_com_yajana_odu_pdf_PdfNative_objects(JNIEnv *env, jobject thiz, jlong document, jint page_index) {
    FPDF_PAGE page;
    int count;
    int index;
    jfloatArray array;
    jfloat *values = NULL;
    int written = 0;
    int capacity = 0;
    (void) thiz;
    if (document == 0 || !api.ready) return NULL;
    page = api.load_page((FPDF_DOCUMENT) (intptr_t) document, page_index);
    if (page == NULL) return NULL;
    count = api.obj_count(page);
    for (index = 0; index < count; index++) {
        if (!emit_object(api.obj_at(page, index), index, &values, &written, &capacity)) {
            free(values);
            api.close_page(page);
            return NULL;
        }
    }
    array = (*env)->NewFloatArray(env, written * 8);
    if (array != NULL && written > 0) (*env)->SetFloatArrayRegion(env, array, 0, written * 8, values);
    free(values);
    api.close_page(page);
    return array;
}

JNIEXPORT jintArray JNICALL Java_com_yajana_odu_pdf_PdfNative_imagePixels(JNIEnv *env, jobject thiz, jlong document, jint page_index, jint object_index) {
    FPDF_PAGE page;
    FPDF_PAGEOBJECT object;
    FPDF_BITMAP bitmap;
    int format, width, height, stride, y, x;
    const unsigned char *buffer;
    jint *pixels;
    jintArray array;
    (void) thiz;
    if (document == 0 || !api.ready || api.image_bitmap == NULL) return NULL;
    page = api.load_page((FPDF_DOCUMENT) (intptr_t) document, page_index);
    if (page == NULL) return NULL;
    if (object_index < 0 || object_index >= api.obj_count(page)) {
        api.close_page(page);
        return NULL;
    }
    object = api.obj_at(page, object_index);
    if (object == NULL || api.obj_type(object) != 3) {
        api.close_page(page);
        return NULL;
    }
    bitmap = api.image_bitmap(object);
    if (bitmap == NULL) {
        api.close_page(page);
        return NULL;
    }
    format = api.bitmap_format(bitmap);
    width = api.bitmap_width(bitmap);
    height = api.bitmap_height(bitmap);
    stride = api.bitmap_stride(bitmap);
    buffer = api.bitmap_buffer(bitmap);
    if (buffer == NULL || width <= 0 || height <= 0 || width > 2000 || height > 2000) {
        api.bitmap_destroy(bitmap);
        api.close_page(page);
        return NULL;
    }
    pixels = malloc((size_t) (width * height + 2) * sizeof(jint));
    if (pixels == NULL) {
        api.bitmap_destroy(bitmap);
        api.close_page(page);
        return NULL;
    }
    pixels[0] = width;
    pixels[1] = height;
    for (y = 0; y < height; y++) {
        for (x = 0; x < width; x++) {
            const unsigned char *pixel = buffer + y * stride;
            unsigned char red = 0, green = 0, blue = 0, alpha = 255;
            if (format == 1) {
                red = green = blue = pixel[x];
            } else if (format == 2) {
                pixel += x * 3;
                blue = pixel[0];
                green = pixel[1];
                red = pixel[2];
            } else {
                pixel += x * 4;
                blue = pixel[0];
                green = pixel[1];
                red = pixel[2];
                if (format == 4) alpha = pixel[3];
            }
            pixels[2 + y * width + x] = ((jint) alpha << 24) | ((jint) red << 16) | ((jint) green << 8) | blue;
        }
    }
    array = (*env)->NewIntArray(env, width * height + 2);
    if (array != NULL) (*env)->SetIntArrayRegion(env, array, 0, width * height + 2, pixels);
    free(pixels);
    api.bitmap_destroy(bitmap);
    api.close_page(page);
    return array;
}
