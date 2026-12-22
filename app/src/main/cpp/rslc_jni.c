#include <jni.h>
#include <stdio.h>
#include <gfx/shaders/rslc.h>

static void put_string(JNIEnv *env, jobjectArray array, unsigned index, const char *text)
{
   jstring item;
   if ((*env)->ExceptionCheck(env))
      return;
   item = (*env)->NewStringUTF(env, text);
   if (item)
   {
      (*env)->SetObjectArrayElement(env, array, (jsize)index, item);
      (*env)->DeleteLocalRef(env, item);
   }
}

JNIEXPORT jobjectArray JNICALL
Java_dev_pako_bfi_effects_RetroArchCompiler_compileNative(JNIEnv *env, jobject self,
      jstring source, jboolean vertex)
{
   struct rslc_opts opts = {0};
   struct rslc_names names = {0};
   struct rslc_result result = {0};
   char message[2048] = {0}, number[16];
   const char *text;
   jobjectArray output = NULL;
   jclass string_class;
   const struct rslc_member *members[2];
   const struct rslc_sampler *samplers;
   unsigned i, k, active[2] = {0}, index = 4;
   jsize length;
   (void)self;
   if (!source)
      return NULL;
   length = (*env)->GetStringUTFLength(env, source);
   if (length > 8 * 1024 * 1024)
   {
      (*env)->ThrowNew(env, (*env)->FindClass(env, "java/lang/IllegalArgumentException"), "Shader stage exceeds 8 MiB");
      return NULL;
   }
   text = (*env)->GetStringUTFChars(env, source, NULL);
   if (!text)
      return NULL;
   names.varying_prefix = "_fosforo_varying_";
   names.push_block = "FosforoPush";
   names.push_instance = "_fosforo_push";
   opts.names = &names;
   opts.dst = RSLC_DST_GLSL_ES;
   opts.version = 310;
   opts.es = true;
   opts.arena_cap = 16u * 1024u * 1024u;
   opts.err = message;
   opts.err_cap = sizeof(message);
   if (!rslc_compile(text, (size_t)length,
            vertex ? RSLC_STAGE_VERTEX : RSLC_STAGE_FRAGMENT, &opts, &result))
   {
      (*env)->ReleaseStringUTFChars(env, source, text);
      (*env)->ThrowNew(env, (*env)->FindClass(env, "java/lang/IllegalArgumentException"), message);
      return NULL;
   }
   (*env)->ReleaseStringUTFChars(env, source, text);
   for (k = 0; k < 2; k++)
   {
      const struct rslc_block *block = k ? &result.refl->push : &result.refl->ubo;
      members[k] = (const struct rslc_member *)((const char *)result.blob + block->members);
      for (i = 0; i < block->member_count; i++)
      {
         if (!members[k][i].active)
            continue;
         if (members[k][i].array_len || members[k][i].base == RSLC_BASE_VOID)
         {
            snprintf(message, sizeof(message), "Unsupported active uniform array or struct: %s", RSLC_STR(result.blob, members[k][i].name));
            (*env)->ThrowNew(env, (*env)->FindClass(env, "java/lang/IllegalArgumentException"), message);
            rslc_result_free(&result, &opts);
            return NULL;
         }
         active[k]++;
      }
   }
   string_class = (*env)->FindClass(env, "java/lang/String");
   if (string_class)
      output = (*env)->NewObjectArray(env, (jsize)(4 + active[0] * 2 + active[1] + result.refl->sampler_count), string_class, NULL);
   if (output)
   {
      put_string(env, output, 0, result.text);
      put_string(env, output, 1, result.refl->ubo.present ? RSLC_STR(result.blob, result.refl->ubo.name) : "");
      snprintf(number, sizeof(number), "%u", active[0]);
      put_string(env, output, 2, number);
      snprintf(number, sizeof(number), "%u", active[1]);
      put_string(env, output, 3, number);
      for (k = 0; k < 2; k++)
      {
         const struct rslc_block *block = k ? &result.refl->push : &result.refl->ubo;
         for (i = 0; i < block->member_count; i++)
         {
            if (!members[k][i].active)
               continue;
            if (!k)
            {
               snprintf(number, sizeof(number), "%u", members[k][i].offset);
               put_string(env, output, index++, number);
            }
            put_string(env, output, index++, RSLC_STR(result.blob, members[k][i].name));
         }
      }
      samplers = (const struct rslc_sampler *)((const char *)result.blob + result.refl->samplers);
      for (i = 0; i < result.refl->sampler_count; i++)
         put_string(env, output, index++, RSLC_STR(result.blob, samplers[i].name));
   }
   rslc_result_free(&result, &opts);
   return output;
}
